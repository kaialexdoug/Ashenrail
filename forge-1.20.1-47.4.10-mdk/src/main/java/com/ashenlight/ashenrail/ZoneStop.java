package com.ashenlight.ashenrail;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// How a train stops by itself on the plates of a train assembler. Every locomotive has one of these,
// on the server, and it does something only while someone drives that locomotive.
//
// It looks along the track ahead, the way the train is going, for plates that point that way too, and
// tells the driver how far off they are (see ZoneHud): in yellow while the train can still stop on them,
// in red once it is too fast for that. While the driver holds the key for it and the train can stop,
// it has the lever: it pulls for as long as it can, then brakes just as hard as it takes, and the middle
// of the car that goes first comes to rest on the middle of the plates.
//
// How hard that is it finds out by trying: it works out, tick by tick and with the very rules the train
// rolls by (TrainCar.nextSpeed), where the train would stop.
public final class ZoneStop {
    // what the driver is told
    public static final byte NONE = 0, IN_REACH = 1, TOO_FAST = 2, OCCUPIED = 3;

    // From how far off the plates are seen, in blocks. A train that is so fast that it would be too late
    // by then sees them sooner: this many ticks before it has to brake.
    private static final double RANGE = 50.0d;
    private static final double AHEAD_OF_TIME = 60.0d;

    // How hard it brakes, as a part of all there is, when it can choose. Once it brakes it does not pull
    // again, unless braking as little as EASY would do.
    private static final double COMFORTABLE = 0.7d, EASY = 0.4d;
    // it brakes less and less below this speed, in blocks per tick, down to this part at a stand
    private static final double SOFT_BELOW = 0.12d, SOFTEST = 0.35d;

    // no train takes longer than this to stop, in ticks
    private static final int LONGEST_STOP = 3000;

    // nearer than this it is there; and the last bit, when it is that slow, it creeps, in blocks (per tick)
    private static final double THERE = 1.0e-3d;
    private static final double LAST_BIT = 0.02d, SLOW = 0.01d, CREEPS = 0.004d;

    private final TrainCar locomotive;
    // who is holding the key
    private Entity holder = null;
    // whether it has the lever, and whether it has begun to brake
    private boolean driving = false, braking = false;

    // how far the train has to go, and whether that is the way the locomotive's nose points
    private double distance = 0.0d;
    private boolean noseFirst = true;

    ZoneStop(TrainCar locomotive) {
        this.locomotive = locomotive;
    }

    // server: the driver has pressed the key, or has let go of it
    public void hold(Player driver, boolean held) {
        this.holder = held ? driver : null;
    }

    // Called every tick before the train's speed changes. True if it has set the locomotive's effort
    // itself, in place of the lever.
    boolean drive() {
        TrainCar car = this.locomotive;
        if (!(car.getFirstPassenger() instanceof Player driver) || car.isDerailed()) return this.rest(NONE, 0.0d);
        if (this.holder != driver) this.holder = null;

        double speed = Math.abs(car.speed), effort = car.getEffort(), top = car.getCruisingSpeed();
        this.noseFirst = car.speed != 0.0d ? car.speed > 0.0d : !car.isReversed();

        double least = stoppingDistance(speed, effort, 1.0d, top);
        Zone zone = this.find(Math.max(RANGE, least + speed * AHEAD_OF_TIME));
        if (zone == null) return this.rest(NONE, 0.0d);
        this.distance = zone.distance;

        // on the plates: it stays there while the key is held
        if (zone.distance < THERE && (speed == 0.0d || this.driving)) {
            if (!this.driving || this.holder == null) return this.rest(NONE, 0.0d);
            car.tellZone(NONE, 0.0d);
            car.driveAt(0.0d);
            return true;
        }

        boolean canStop = this.driving || least <= zone.distance;
        byte notice = zone.occupied ? OCCUPIED : canStop ? IN_REACH : TOO_FAST;
        if (this.holder == null || notice != IN_REACH) {
            // (a train that stands is told nothing, until its driver asks for it)
            return this.rest(this.holder == null && speed == 0.0d ? NONE : notice, zone.distance);
        }
        car.tellZone(notice, zone.distance);

        if (!this.driving) {
            this.driving = true;
            this.braking = false;
            // (the other locomotives of the train do not pull against it)
            for (TrainCar other : car.getGroupCars()) {
                if (other != car && other.isLocomotive()) other.setLever(0);
            }
        }
        car.driveAt(this.plan(speed, effort, top));
        return true;
    }

    private boolean rest(byte notice, double distance) {
        this.driving = false;
        this.locomotive.tellZone(notice, distance);
        return false;
    }

    // the effort for this tick
    private double plan(double speed, double effort, double top) {
        // pulling is no use with no power, or with the reverser set the other way
        boolean pulls = this.locomotive.isPowered() && this.noseFirst != this.locomotive.isReversed();
        double more = TrainCar.eased(effort, pulls ? 1.0d : 0.0d);
        double faster = nextSpeed(speed, more, top);

        this.braking = stoppingDistance(faster, more, this.braking ? EASY : COMFORTABLE, top) > this.distance - faster;
        if (!this.braking) return more;

        // as hard as it takes to stop right there
        double least = 0.0d, most = 1.0d;
        for (int i = 0; i < 30; i++) {
            double brake = (least + most) / 2.0d;
            if (stoppingDistance(speed, effort, brake, top) > this.distance) least = brake;
            else most = brake;
        }
        return TrainCar.eased(effort, -most * softness(speed));
    }

    // Called with the speed the train has after this tick's pulling or braking, in the locomotive's own
    // terms. The last step of the way is exactly as long as what is left.
    double settle(double speed) {
        if (!this.driving) return speed;
        double way = this.noseFirst ? 1.0d : -1.0d, ahead = speed * way;

        if (this.distance < THERE) return 0.0d;
        if (ahead >= this.distance) return this.distance * way;
        if (this.distance < LAST_BIT && ahead < SLOW) return Math.min(this.distance, Math.max(ahead, CREEPS)) * way;
        return speed;
    }

    // ---- where the train would stop ---------------------------------------------------------------

    private static double softness(double speed) {
        return Mth.clamp(SOFTEST + (1.0d - SOFTEST) * speed / SOFT_BELOW, SOFTEST, 1.0d);
    }

    // (the same as the train will do: see TrainCar.getPowerAt and getBrake)
    private static double nextSpeed(double speed, double effort, double top) {
        return TrainCar.nextSpeed(speed, effort > 0.0d && speed <= top ? effort : 0.0d, Math.max(0.0d, -effort), top);
    }

    // how far a train goes until it stands, if it brakes this hard from now on
    private static double stoppingDistance(double speed, double effort, double brake, double top) {
        double gone = 0.0d;
        for (int tick = 0; tick < LONGEST_STOP; tick++) {
            effort = TrainCar.eased(effort, -brake * softness(speed));
            speed = nextSpeed(speed, effort, top);
            if (speed <= 0.0d) break;
            gone += speed;
        }
        return gone;
    }

    // ---- the plates ahead -------------------------------------------------------------------------

    // how far the middle of the car that goes first is from the middle of the plates, along the track, and
    // whether a car is in the way there, or on the way there
    private record Zone(double distance, boolean occupied) {}

    private record Plates(AssemblyTrack track, double distance, boolean towardB) {}

    // the next plates within `range` blocks that point the way the train goes, or null
    private Zone find(double range) {
        Level level = this.locomotive.level();

        // the car at the head of the train, the way it is going
        List<TrainCar> cars = this.locomotive.getGroupCars();
        boolean towardFront = this.noseFirst == this.locomotive.getTrainFacing() > 0.0d;
        TrainCar first = towardFront ? cars.get(0) : cars.get(cars.size() - 1);
        boolean forward = towardFront == first.getTrainFacing() > 0.0d;

        // the plates around, by the track they are on
        Map<TrackEdge, Plates> plates = new HashMap<>();
        Vec3 here = first.position();
        for (TrainAssemblerBlockEntity assembler : TrainAssemblerBlockEntity.loaded(level)) {
            AssemblyTrack track = assembler.getTrack();
            if (track == null || track.middle().distanceToSqr(here) > range * range) continue;
            TrackEdge edge = track.edge(level);
            if (edge == null) continue;

            // (of two on the same piece of track, the one that is met first)
            Plates these = new Plates(track, edge.project(track.middle()), track.facesNodeB(edge)), others = plates.get(edge);
            if (others == null || others.towardB != these.towardB || (these.distance < others.distance) == these.towardB) plates.put(edge, these);
        }
        if (plates.isEmpty()) return null;

        // Along the track, the way the train will take. It is followed a little further than the plates:
        // a car that stands beyond them can reach over them.
        TrackRoute way = new TrackRoute();
        way.copyFrom(first.route());
        TrackCursor cursor = first.cursor(way);
        TrackGraph graph = TrackGraph.get(level);

        double walked = 0.0d, found = Double.POSITIVE_INFINITY, blocked = Double.POSITIVE_INFINITY;
        AssemblyTrack track = null;
        for (int hop = 0; hop < 64 && walked <= Math.min(range, found + AssemblyTrack.LENGTH * 2); hop++) {
            boolean towardB = cursor.headsTowardB(forward);
            double sign = towardB ? 1.0d : -1.0d;

            Plates these = plates.get(cursor.edge);
            if (these != null && these.towardB == towardB && track == null) {
                double gap = (these.distance - cursor.distance) * sign;
                if (gap > -THERE) {
                    found = walked + Math.max(0.0d, gap);
                    track = these.track;
                }
            }
            for (TrainCar other : cursor.edge.getTrainCars()) {
                double gap = (other.getDistanceAlongEdge() - cursor.distance) * sign;
                if (gap < 0.0d || cars.contains(other)) continue;
                blocked = Math.min(blocked, walked + gap - TrainCar.getSpacingBetweenCars(first, other));
            }

            walked += cursor.room(forward);
            if (!cursor.cross(graph, forward)) break;
        }
        if (track == null || found > range) return null;

        boolean occupied = blocked < found - TrainCar.TOUCHING;
        for (TrainCar there : track.carsOn(level)) occupied |= there.isLoose();
        return new Zone(found, occupied);
    }
}
