package com.ashenlight.ashenrail;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Drives a train by its schedule (see Schedule). Every locomotive has one of these, on the server, and all
// those of one train have the same schedule; while it runs, the one it was started with drives, with the
// levers and the reversers of all of them.
//
// From stop to stop: it has the way worked out (see TrackPlan), tells the train's route which way to take
// where the track divides, and goes as fast as it can. Ahead of a curve it slows down to what is smooth
// there (see CurveSpeed), and it comes to rest with the middle of its first car on the station's plate (see
// Approach). It stops short of another train that stands in its way, and goes on when that is gone. It does
// all that where nothing is loaded as well (see TrainYard); while it waits at a stop, it has the chunks there
// loaded (see TrainChunks).
//
// The schedule is paused when somebody takes one of the levers, and when there is no way to the next stop.
// It is run again from where it was then, or set back to its beginning.
final class Autopilot {
    // how hard it pulls, and how hard it brakes ahead of a curve, as a part of all there is
    private static final double PULL = 0.8d, BRAKE = 0.5d;
    // how far ahead it looks, in blocks, at least; and how much sooner than it has to brake, in ticks
    private static final double LOOK = 48.0d, SOONER = 60.0d;
    // how far from another car it stops, and how far from where the world is not loaded yet, in blocks
    private static final double KEEP_OFF = 3.0d, KEEP_BACK = 12.0d;
    // it does not set off for less than this, if it stands behind something
    private static final double WORTH_IT = 4.0d;
    // a platform is taken while a car of another train is this near to its plate, and not only by half its length
    private static final double PLATFORM_ROOM = 2.0d;

    // in ticks: between two looks for a free platform, and for power; for a way, and at the chunks; and how long
    // it waits for the rest of its train when the world was loaded, and for the chunks at a stop
    private static final int LOOK_ROUND = 40, TRY_AGAIN = 5, PATIENCE = 400;

    // what it is doing (see `status`)
    private enum Doing { NOTHING, TRAVELLING, WAITING, BLOCKED, NO_WAY, NO_POWER, NO_STOPS, FINISHED, PAUSED }

    // how the schedule stands, for the train menu: at its beginning, and not running; running; or paused
    enum State { READY, RUNNING, PAUSED }

    private final TrainCar locomotive;
    private Schedule schedule = new Schedule();
    private boolean running = false, paused = false;
    // who ran it: they are told when it pauses, if nobody is aboard
    private UUID startedBy = null;
    private Doing doing = Doing.NOTHING;

    // the stop it is going to, or waits at: where in the schedule that is, and its key, once it has been
    // chosen (the schedule can be changed meanwhile); and how long it still waits there, in ticks (0: it is
    // on its way)
    private int place = 0;
    private UUID heading = null;
    private int waiting = 0;
    // where it stood, if it was waiting when it was paused
    private Vec3 pausedAt = null;
    // whether it has been to any since it was started
    private boolean arrived = false;
    private Component headingTitle = Component.empty();

    // the way there, and which leg of it the train is on
    private TrackPlan plan = null;
    private int leg = 0;
    private int seenRevision = -1;
    private TrainCar front = null, rear = null;
    // the radius of each curve on the way, where it is tightest
    private final Map<TrackEdge, Double> curves = new HashMap<>();

    private final Approach approach = new Approach();
    private final TrainChunks chunks = new TrainChunks();
    private double effort = 0.0d;
    // whether this tick's speed is to bring it exactly to the spot it stops on, and how far that is
    private boolean settles = false;
    private double distance = 0.0d;
    private int ticks = 0, nextTry = 0;

    // how many cars its train had when it was saved, until they are together again
    private int missing = 0, patience = 0;

    Autopilot(TrainCar locomotive) {
        this.locomotive = locomotive;
    }

    // ---- which one drives -------------------------------------------------------------------------

    // the one that drives this train, or null if its schedule does not run
    static Autopilot driving(List<TrainCar> cars) {
        for (TrainCar car : cars) {
            if (car.isLocomotive() && car.autopilot().running) return car.autopilot();
        }
        return null;
    }

    // the one whose schedule is the train's: that one, or the one that was paused, or the first that has any
    static Autopilot of(TrainCar locomotive) {
        List<TrainCar> cars = locomotive.getGroupCars();
        Autopilot driving = driving(cars);
        if (driving != null) return driving;
        for (TrainCar car : cars) {
            if (car.isLocomotive() && car.autopilot().paused) return car.autopilot();
        }
        for (TrainCar car : cars) {
            if (car.isLocomotive() && !car.autopilot().schedule.isEmpty()) return car.autopilot();
        }
        return locomotive.autopilot();
    }

    Schedule schedule() {
        return this.schedule;
    }

    boolean isRunning() {
        return this.running;
    }

    State state() {
        return this.running ? State.RUNNING : this.paused ? State.PAUSED : State.READY;
    }

    UUID heading() {
        return this.heading;
    }

    // ---- what the driver does ---------------------------------------------------------------------

    // gives every locomotive of the train this schedule
    void write(Schedule schedule) {
        for (TrainCar car : this.locomotive.getGroupCars()) {
            if (car.isLocomotive()) car.autopilot().schedule = schedule;
        }
        // (the stop it is going to may be another station now)
        this.plan = null;
        this.nextTry = 0;
    }

    // It goes on from where it was when it was paused; if the stop it was going to is gone, or it had finished,
    // from the top.
    void start(Player by) {
        if (this.running || this.schedule.isEmpty() || this.locomotive.isDerailed()) return;
        // (it was waiting at a stop: for what is left of that, if it has not been driven on since)
        if (this.waiting > 0 && this.pausedAt != null && this.pausedAt.distanceToSqr(this.locomotive.position()) > 1.0d) this.goOn();
        if (this.heading != null ? this.find(this.heading) < 0 : this.place >= this.schedule.stops().size()) this.toBeginning();

        this.running = true;
        this.paused = false;
        this.startedBy = by.getUUID();
        this.doing = Doing.TRAVELLING;
        this.plan = null;
        this.nextTry = 0;
        this.missing = 0;
        this.patience = PATIENCE;
        this.arrived = false;
        this.ticks = 0;
        this.effort = this.locomotive.getEffort();
    }

    // back to the first stop, and not running
    void reset() {
        this.toBeginning();
        this.paused = false;
        if (this.running) {
            this.end(Doing.NOTHING);
            this.brake();
        } else this.doing = Doing.NOTHING;
    }

    private void toBeginning() {
        this.place = 0;
        this.heading = null;
        this.waiting = 0;
    }

    private void end(Doing why) {
        if (!this.running) return;
        this.running = false;
        this.doing = why;
        this.plan = null;
        this.settles = false;
        this.locomotive.route().plan(Map.of());
        if (this.locomotive.level() instanceof ServerLevel level) this.chunks.letGo(level, this.locomotive.getUUID());
        for (TrainCar car : this.locomotive.getGroupCars()) {
            if (car.isLocomotive()) car.tellZone(ZoneStop.NONE, 0.0d);
        }
    }

    // The driver has moved one of the levers of this locomotive, or steers: the train is theirs. The other
    // locomotives of the train, where nobody is, stop pulling.
    static void takeOver(TrainCar locomotive) {
        Autopilot driving = driving(locomotive.getGroupCars());
        if (driving == null) return;
        driving.stop(Doing.PAUSED, "message.ashenrail.schedule.paused");
        for (TrainCar car : locomotive.getGroupCars()) {
            if (car != locomotive && car.isLocomotive()) car.setLever(0);
        }
    }

    // paused in its menu: the train brakes to a stand
    void pause() {
        if (!this.running) return;
        this.stop(Doing.PAUSED, null);
        this.brake();
    }

    private void brake() {
        for (TrainCar car : this.locomotive.getGroupCars()) {
            if (car.isLocomotive()) car.setLever(car == this.locomotive ? -3 : 0);
        }
    }

    // says: what everybody aboard is told, if anything; or if there is nobody, whoever ran the schedule
    private void stop(Doing why, String says) {
        if (this.waiting > 0) this.pausedAt = this.locomotive.position();
        this.end(why);
        this.paused = true;
        if (says == null || this.locomotive.level().getServer() == null) return;

        Component notice = Component.translatable(says);
        boolean told = false;
        for (TrainCar car : this.locomotive.getGroupCars()) {
            for (Entity rider : car.getPassengers()) {
                if (!(rider instanceof Player player)) continue;
                player.sendSystemMessage(notice);
                told = true;
            }
        }
        Player runner = told || this.startedBy == null ? null : this.locomotive.level().getServer().getPlayerList().getPlayer(this.startedBy);
        if (runner != null) runner.sendSystemMessage(notice);
    }

    // the locomotive is off the track, or gone
    void wrecked() {
        this.end(Doing.NOTHING);
    }

    // what the train is doing, for its menu
    Component status() {
        String key = "gui.ashenrail.schedule.status." + this.doing.name().toLowerCase(java.util.Locale.ROOT);
        return this.doing == Doing.WAITING ? Component.translatable(key, this.headingTitle, (this.waiting + 19) / 20)
                : Component.translatable(key, this.headingTitle);
    }

    // ---- every tick -------------------------------------------------------------------------------

    // Called before the train's speed changes, in place of what the levers ask for. cars: the train, from
    // its front to its rear. speed: in blocks per tick, positive = toward its front.
    void drive(List<TrainCar> cars, double speed) {
        ServerLevel level = (ServerLevel) this.locomotive.level();
        TrackGraph graph = TrackGraph.get(level);
        this.ticks++;
        this.settles = false;

        for (TrainCar car : cars) {
            if (car == this.locomotive || !car.isLocomotive()) continue;
            // (two trains with schedules have been coupled together: this one's counts)
            if (car.autopilot().running) car.autopilot().end(Doing.NOTHING);
        }

        double wanted = this.follow(level, graph, cars, speed);
        // (the schedule is done, or there is no way on)
        if (!this.running) wanted = 0.0d;
        else if (this.ticks % TRY_AGAIN == 1) this.chunks.keep(level, this.locomotive.getUUID(), this.waiting > 0 ? chunksOf(cars) : LongSet.of());

        this.effort = wanted;
        for (TrainCar car : cars) {
            if (car.isLocomotive()) car.driveAt(car.isPowered() ? wanted : Math.min(0.0d, wanted));
        }
    }

    // every chunk that any part of the train is in
    private static LongSet chunksOf(List<TrainCar> cars) {
        LongSet chunks = new LongOpenHashSet();
        for (TrainCar car : cars) {
            AABB box = car.getBoundingBox();
            for (int x = Mth.floor(box.minX) >> 4; x <= Mth.floor(box.maxX) >> 4; x++) {
                for (int z = Mth.floor(box.minZ) >> 4; z <= Mth.floor(box.maxZ) >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
            }
        }
        return chunks;
    }

    // called with the speed that came of it
    double settle(double speed) {
        if (!this.settles) return speed;
        double way = this.leg().towardFront() ? 1.0d : -1.0d;
        return Approach.settle(Math.max(0.0d, speed * way), this.distance) * way;
    }

    private TrackPlan.Leg leg() {
        return this.plan.legs.get(this.leg);
    }

    // the effort while it is not going anywhere
    private double rest(double speed) {
        return TrainCar.eased(this.effort, speed == 0.0d ? 0.0d : -Approach.COMFORTABLE);
    }

    // the effort for this tick
    private double follow(ServerLevel level, TrackGraph graph, List<TrainCar> cars, double speed) {
        // the world was just loaded, and some of its cars are not coupled to it yet
        if (cars.size() < this.missing && this.patience-- > 0) return this.rest(speed);
        this.missing = 0;

        Collection<Station> stations = Stations.get(level).all();
        if (this.waiting > 0) {
            this.doing = Doing.WAITING;
            // (the time does not count before all of it is there, and can be loaded)
            boolean there = cars.stream().noneMatch(TrainCar::isAway) || this.patience-- <= 0;
            if (speed == 0.0d && there && --this.waiting == 0) this.goOn();
            return this.rest(speed);
        }

        Schedule.Stop stop = this.nextStop(stations);
        if (stop == null) return this.rest(speed);
        List<Station> plates = stop.plates(stations);
        this.headingTitle = stop.title(plates);

        boolean power = this.seeToPower(cars);
        double top = this.topSpeed(cars);
        double going = Math.abs(speed), needs = Approach.stoppingDistance(going, this.effort, Approach.COMFORTABLE, top);

        // is the way still good?
        if (this.plan != null && (this.front != cars.get(0) || this.rear != cars.get(cars.size() - 1) || this.isTrackGone(graph))) this.forget();
        if (this.plan == null) {
            boolean none = this.ticks >= this.nextTry && this.look(graph, cars, speed, needs, stop, plates, false);
            if (this.plan == null) {
                // (a train that rolls has only looked the one way, and looks again once it stands)
                this.doing = Doing.TRAVELLING;
                if (none && speed == 0.0d) this.stop(Doing.NO_WAY, "message.ashenrail.schedule.no_way");
                return this.rest(speed);
            }
        } else if (plates.size() > 1 && this.ticks % LOOK_ROUND == 0 && isTaken(this.plan.goal, cars)) {
            // (the platform it was going to has been taken)
            this.look(graph, cars, speed, needs, stop, plates, true);
        }

        TrackPlan.Leg leg = this.leg();
        double ahead = speed * (leg.towardFront() ? 1.0d : -1.0d);
        // (it still rolls the other way)
        if (ahead < 0.0d) return this.rest(speed);
        if (ahead == 0.0d) this.setReversers(cars, leg.towardFront());
        cars.get(0).route().drive(0, leg.towardFront());

        Ahead way = this.lookAhead(level, graph, cars, leg, Math.max(LOOK, needs + ahead * SOONER));
        if (way == null) {
            // (it is not where it was to be: whoever drove the train before has sent it another way)
            this.forget();
            return this.rest(speed);
        }
        this.tellDriver(cars, way.end);

        // there
        if (ahead == 0.0d && way.end < Approach.THERE) {
            this.arrive(cars, stop);
            return this.rest(speed);
        }

        double target = Math.min(way.end, way.blocked);
        this.doing = !power ? Doing.NO_POWER : Doing.TRAVELLING;
        if (way.blocked < way.end && (target <= 0.0d || ahead == 0.0d && target < WORTH_IT)) {
            this.doing = Doing.BLOCKED;
            return this.rest(speed);
        }
        if (target == way.end) {
            // (something has pushed it: too fast to stop there any more)
            if (ahead > 0.0d && Approach.stoppingDistance(ahead, this.effort, 1.0d, top) > target + 0.1d) {
                this.forget();
                return this.rest(speed);
            }
            this.settles = true;
            this.distance = target;
        }

        double pull = power ? PULL : 0.0d;
        return Math.min(this.withinLimits(ahead, pull, top, way.limits), this.approach.effort(ahead, this.effort, pull, top, target));
    }

    // ---- stops ------------------------------------------------------------------------------------

    private int find(UUID key) {
        List<Schedule.Stop> stops = this.schedule.stops();
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).key.equals(key)) return i;
        }
        return -1;
    }

    // The stop it is going to. One whose station is gone is passed over. Null if there is none, or none any
    // more: then the schedule is done.
    private Schedule.Stop nextStop(Collection<Station> stations) {
        List<Schedule.Stop> stops = this.schedule.stops();
        int known = this.heading == null ? -1 : this.find(this.heading);
        if (known >= 0) this.place = known;

        for (int tried = 0; tried <= stops.size(); tried++) {
            if (this.place >= stops.size()) {
                if (!this.schedule.loop) break;
                this.place = 0;
            }
            if (stops.isEmpty()) break;
            Schedule.Stop stop = stops.get(this.place);
            if (!stop.plates(stations).isEmpty()) {
                if (!stop.key.equals(this.heading)) this.forget();
                this.heading = stop.key;
                return stop;
            }
            this.place++;
        }
        this.finish(this.arrived ? Doing.FINISHED : Doing.NO_STOPS);
        return null;
    }

    private void goOn() {
        this.waiting = 0;
        this.place++;
        this.heading = null;
        this.forget();
    }

    // (the next time, it begins at the top)
    private void finish(Doing why) {
        this.place = 0;
        this.heading = null;
        this.end(why);
    }

    private void arrive(List<TrainCar> cars, Schedule.Stop stop) {
        if (this.leg + 1 < this.plan.legs.size()) {
            // past the junction: now back over it, the other way
            BlockPos junction = this.leg().turnAt();
            this.leg++;
            this.approach.begin();
            cars.get(0).route().plan(this.leg().ways());
            cars.get(0).route().forget(junction);
            return;
        }

        this.arrived = true;
        this.forget();
        for (TrainCar car : cars) {
            if (car.isLocomotive()) car.tellZone(ZoneStop.NONE, 0.0d);
        }
        // (at the last one it has nothing to wait for)
        if (!this.schedule.loop && this.place == this.schedule.stops().size() - 1) this.finish(Doing.FINISHED);
        else {
            this.waiting = Math.max(1, stop.wait * 20);
            this.patience = PATIENCE;
        }
    }

    // ---- the way there ----------------------------------------------------------------------------

    private void forget() {
        this.plan = null;
        this.nextTry = Math.min(this.nextTry, this.ticks + TRY_AGAIN);
    }

    // Looks for the best way to one of these plates. other: only if it is to another one than now. Returns
    // whether there is none.
    private boolean look(TrackGraph graph, List<TrainCar> cars, double speed, double needs, Schedule.Stop stop, List<Station> plates, boolean other) {
        // (track was changed under a car, and it has not found the new one yet)
        for (TrainCar car : cars) {
            if (car.cursor().edge.removed) return false;
        }

        List<TrackPlan.Goal> goals = new ArrayList<>(), free = new ArrayList<>();
        for (Station plate : plates) {
            TrackEdge edge = plate.spot().edge(graph);
            if (edge == null) continue;
            TrackPlan.Goal goal = new TrackPlan.Goal(plate, edge, edge.project(plate.place()));
            goals.add(goal);
            if (!isTaken(goal, cars)) free.add(goal);
        }
        if (other && free.isEmpty()) return false;

        boolean stands = speed == 0.0d;
        TrackRoute route = cars.get(0).route();
        if (stands) route.forgetClear(cars);

        Boolean onlyWay = stands ? null : speed > 0.0d;
        double least = stands ? 0.0d : needs + 1.0d;
        TrackPlan found = TrackPlan.find(graph, route, cars, free, onlyWay, least);
        if (found == null && !other && free.size() < goals.size()) found = TrackPlan.find(graph, route, cars, goals, onlyWay, least);

        // (a train that rolls stops first, and then looks both ways)
        if (!other) this.nextTry = this.ticks + TRY_AGAIN;
        if (found == null) return true;

        this.plan = found;
        this.leg = 0;
        this.seenRevision = graph.getRevision();
        this.front = cars.get(0);
        this.rear = cars.get(cars.size() - 1);
        this.curves.clear();
        this.approach.begin();
        route.plan(this.leg().ways());
        return false;
    }

    private boolean isTrackGone(TrackGraph graph) {
        if (this.seenRevision == graph.getRevision()) return false;
        this.seenRevision = graph.getRevision();
        for (TrackPlan.Leg leg : this.plan.legs) {
            for (TrackEdge edge : leg.edges()) {
                if (edge.removed) return true;
            }
        }
        return false;
    }

    // whether another train stands at this plate
    private static boolean isTaken(TrackPlan.Goal goal, List<TrainCar> cars) {
        for (TrainCar other : goal.edge().getTrainCars()) {
            if (!cars.contains(other) && Math.abs(other.getDistanceAlongEdge() - goal.distance()) < other.getCarLength() / 2.0d + PLATFORM_ROOM) return true;
        }
        return false;
    }

    // ---- what is ahead ----------------------------------------------------------------------------

    // no faster than this, in blocks per tick, from so many blocks ahead on
    private record Limit(double from, double speed) {}

    // how far it is to the end of this leg, as far as it was looked; how far the train can go for now; and
    // the limits on the way
    private record Ahead(double end, double blocked, List<Limit> limits) {}

    // Goes along the way for `range` blocks. Null if that does not lead where this leg ends.
    private Ahead lookAhead(ServerLevel level, TrackGraph graph, List<TrainCar> cars, TrackPlan.Leg leg, double range) {
        TrainCar first = leg.towardFront() ? cars.get(0) : cars.get(cars.size() - 1);
        boolean forward = leg.towardFront() == first.getTrainFacing() > 0.0d;
        double half = first.getCarLength() / 2.0d;
        boolean ridden = cars.stream().anyMatch(TrainCar::carriesPlayer);

        List<Limit> limits = new ArrayList<>();
        for (TrainCar car : cars) limits.add(new Limit(0.0d, this.smooth(car.cursor().edge)));

        TrackCursor cursor = first.cursor();
        double walked = 0.0d, end = Double.POSITIVE_INFINITY, blocked = Double.POSITIVE_INFINITY;
        for (int hop = 0; hop < 256 && walked <= Math.min(range, end + half + KEEP_BACK); hop++) {
            TrackEdge edge = cursor.edge;
            boolean towardB = cursor.headsTowardB(forward);
            double sign = towardB ? 1.0d : -1.0d;
            if (end == Double.POSITIVE_INFINITY) {
                if (!leg.edges().contains(edge)) return null;
                double gap = (leg.distance() - cursor.distance) * sign;
                if (edge == leg.edge() && towardB == leg.towardB() && gap > -Approach.THERE) end = walked + Math.max(0.0d, gap);
            }

            limits.add(new Limit(Math.max(0.0d, walked - half), this.smooth(edge)));

            for (TrainCar other : edge.getTrainCars()) {
                double gap = (other.getDistanceAlongEdge() - cursor.distance) * sign;
                if (gap < 0.0d || cars.contains(other)) continue;
                double room = walked + gap - TrainCar.getSpacingBetweenCars(first, other);
                if (room < end - Approach.THERE) blocked = Math.min(blocked, room - KEEP_OFF);
            }

            // (Somebody who rides it is not taken to where the world is not loaded for them yet. It is looked at
            // every half a chunk, and at the last of it.)
            double left = cursor.room(forward), last = Math.min(left, Math.min(range, end + half) - walked);
            for (double on = 0.0d; ridden && last >= 0.0d && on < last + 8.0d; on += 8.0d) {
                double there = Math.min(on, last);
                BlockPos spot = BlockPos.containing(edge.positionAt(cursor.distance + there * sign));
                if (!level.isPositionEntityTicking(spot)) blocked = Math.min(blocked, walked + there - KEEP_BACK);
            }

            walked += left;
            if (!cursor.cross(graph, forward)) {
                if (end == Double.POSITIVE_INFINITY) return null;
                break;
            }
        }
        limits.sort(Comparator.comparingDouble(Limit::from));
        return new Ahead(end, blocked, limits);
    }

    // how fast it goes on this piece of track, by the tightest place of it
    private double smooth(TrackEdge edge) {
        if (!edge.isCurve()) return TrainCar.MAX_SPEED;
        return CurveSpeed.smooth(this.curves.computeIfAbsent(edge, curve -> {
            double radius = Double.POSITIVE_INFINITY;
            for (double at = 0.0d; at <= curve.length; at += 0.5d) radius = Math.min(radius, curve.radiusAt(at));
            return radius;
        }));
    }

    // ---- driving ----------------------------------------------------------------------------------

    // The most effort with which the train, if it brakes after this tick, is never faster than it may be.
    private double withinLimits(double speed, double pull, double top, List<Limit> limits) {
        double most = TrainCar.eased(this.effort, pull), least = TrainCar.eased(this.effort, -BRAKE);
        if (keeps(speed, most, BRAKE, top, limits)) return most;
        if (!keeps(speed, least, BRAKE, top, limits)) {
            return keeps(speed, least, Approach.COMFORTABLE, top, limits) ? least : TrainCar.eased(this.effort, -1.0d);
        }
        for (int i = 0; i < 12; i++) {
            double effort = (least + most) / 2.0d;
            if (keeps(speed, effort, BRAKE, top, limits)) least = effort;
            else most = effort;
        }
        return least;
    }

    // effort: in this tick; from then on it goes over to braking this hard
    private static boolean keeps(double speed, double effort, double brake, double top, List<Limit> limits) {
        double gone = 0.0d, slowest = Double.POSITIVE_INFINITY;
        for (Limit limit : limits) slowest = Math.min(slowest, limit.speed);

        while (true) {
            speed = Approach.nextSpeed(speed, effort, top);
            gone += speed;
            for (Limit limit : limits) {
                if (limit.from > gone) break;
                if (speed > limit.speed + 1.0e-4d) return false;
            }
            if (effort <= 0.0d && speed <= slowest) return true;
            effort = TrainCar.eased(effort, -brake);
        }
    }

    // every locomotive of the train is set to pull this way
    private void setReversers(List<TrainCar> cars, boolean towardFront) {
        for (TrainCar car : cars) {
            if (car.isLocomotive() && car.isReversed() == (car.getTrainFacing() > 0.0d == towardFront)) car.toggleReversed();
        }
    }

    // switches the locomotives on that can be, and tells whether one is
    private boolean seeToPower(List<TrainCar> cars) {
        boolean any = false;
        for (TrainCar car : cars) {
            if (!car.isLocomotive()) continue;
            if (this.ticks % LOOK_ROUND == 1 && car.hasPowerSwitch() && !car.isPowered() && car.hasPowerSupply()) car.switchPower(true);
            any |= car.isPowered();
        }
        return any;
    }

    private double topSpeed(List<TrainCar> cars) {
        double top = 0.0d, any = 0.0d;
        for (TrainCar car : cars) {
            if (!car.isLocomotive()) continue;
            any = Math.max(any, car.getCruisingSpeed());
            if (car.isPowered()) top = Math.max(top, car.getCruisingSpeed());
        }
        return top > 0.0d ? top : any;
    }

    private void tellDriver(List<TrainCar> cars, double end) {
        boolean known = end < Double.POSITIVE_INFINITY && this.leg == this.plan.legs.size() - 1;
        for (TrainCar car : cars) {
            if (car.isLocomotive()) car.tellZone(known ? ZoneStop.IN_REACH : ZoneStop.NONE, known ? end : 0.0d, this.headingTitle);
        }
    }

    // ---- saving -----------------------------------------------------------------------------------

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Schedule", this.schedule.toTag());
        tag.putBoolean("Running", this.running);
        tag.putBoolean("Paused", this.paused);
        if (this.startedBy != null) tag.putUUID("StartedBy", this.startedBy);
        tag.putInt("Place", this.place);
        if (this.heading != null) tag.putUUID("Heading", this.heading);
        tag.putInt("Waiting", this.waiting);
        tag.putBoolean("Arrived", this.arrived);
        if (this.running) tag.putInt("Cars", Math.max(this.missing, this.locomotive.getGroupSize()));
        return tag;
    }

    boolean isBlank() {
        return this.schedule.isEmpty() && this.state() == State.READY;
    }

    void load(CompoundTag tag) {
        this.schedule = Schedule.fromTag(tag.getCompound("Schedule"));
        this.running = tag.getBoolean("Running");
        this.place = Math.max(0, tag.getInt("Place"));
        this.heading = tag.hasUUID("Heading") ? tag.getUUID("Heading") : null;
        this.waiting = tag.getInt("Waiting");
        this.arrived = tag.getBoolean("Arrived");
        // (older worlds do not say: one that had set out, and does not run, was stopped on its way)
        this.paused = !this.running && (tag.contains("Paused") ? tag.getBoolean("Paused") : this.heading != null || this.place > 0);
        this.startedBy = tag.hasUUID("StartedBy") ? tag.getUUID("StartedBy") : null;
        this.missing = tag.getInt("Cars");
        this.patience = PATIENCE;
        this.doing = this.running ? Doing.TRAVELLING : this.paused ? Doing.PAUSED : Doing.NOTHING;
    }
}
