package com.ashenlight.ashenrail;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.*;

import static com.ashenlight.ashenrail.TrainCar.*;

public class TrainAssembly {
    private final List<TrainCar> cars = new ArrayList<>();

    // Positive means toward the front of the train (index 0). The cars can each face either
    // way and sit on different pieces of track, so this is the one direction they all share;
    // every car turns it into its own forward or reverse (see TrainCar.getTrainFacing).
    public double assemblySpeed = 0d;

    // which way the train goes where the track divides: one way for all of its cars
    public final TrackRoute route = new TrackRoute();

    // Ordered front to rear - index 0 is the lead car. Callers build that order; the assembly
    // does not try to infer it, because "front" is about how the cars face, not where they sit
    // on the edge.
    public TrainAssembly(List<TrainCar> orderedCars) {
        setCars(orderedCars);
    }

    public void setCars(List<TrainCar> orderedCars) {
        // copy first: the caller's list may be built from this assembly's own car list
        List<TrainCar> incoming = new ArrayList<>(orderedCars);

        this.cars.clear();
        this.cars.addAll(incoming);

        for (TrainCar car : this.cars) {
            // a car that joins brings what its old train remembers of the junctions it is at
            if (car.getAssembly() != this) this.route.learn(car.route());
            car.setAssembly(this);
        }
    }

    @Override
    public String toString() {
        if (cars.isEmpty()) return "TrainAssembly[Empty]";

        StringBuilder sb = new StringBuilder("TrainAssembly[");
        for (int i = 0; i < cars.size(); i++) {
            sb.append(cars.get(i).getId());
            if (i < cars.size()-1) {
                sb.append(" -> ");
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public List<TrainCar> getCars() {
        return cars;
    }

    public TrainCar getLead() {
        return cars.get(0);
    }

    public TrainCar getRear() {
        return cars.get(cars.size()-1);
    }

    public List<TrainCar> getLocomotives() {
        ArrayList<TrainCar> locomotives = new ArrayList<TrainCar>();
        for (TrainCar car : this.cars) {
            if (car.isLocomotive()) {
                locomotives.add(car);
            }
        }

        return locomotives;
    }

    // minecraft's tick order appears to be from lower entity id's to higher ones, so we need to get the
    // lowest id car in the assembly in order to determine the coordinator.
    public TrainCar getTickCoordinator() {
        TrainCar coordinator = this.cars.get(0);

        for (TrainCar car : this.cars) {
            if (car.getId() < coordinator.getId()) {
                coordinator = car;
            }
        }

        return coordinator;
    }

    public int getIndex(TrainCar car) {
        return cars.indexOf(car);
    }

    public int size() {
        return cars.size();
    }

    // Losing a car from the middle of a consist leaves two halves that are no longer connected
    // to each other, so the assembly has to come apart with it - otherwise the rigid step would
    // keep dragging the far half along through the gap where the car used to be.
    //
    // The half holding the original index 0 keeps this assembly; the other half becomes a new
    // one. A half left with a single car is not an assembly at all, just a lone car again.
    public void removeCar(TrainCar car) {
        int index = cars.indexOf(car);
        if (index < 0) return;

        // copy before clearing - subList is a view onto the list we are about to empty
        List<TrainCar> front = new ArrayList<>(cars.subList(0, index));
        List<TrainCar> back = new ArrayList<>(cars.subList(index + 1, cars.size()));

        // both halves keep coasting at whatever the whole train was doing
        double inheritedSpeed = this.assemblySpeed;

        car.setAssembly(null);
        this.cars.clear();

        if (front.size() >= 2) {
            setCars(front); // this assembly carries on as the front half
        } else {
            detach(front, inheritedSpeed);
        }

        if (back.size() >= 2) {
            TrainAssembly split = new TrainAssembly(back);
            split.assemblySpeed = inheritedSpeed;
        } else {
            detach(back, inheritedSpeed);
        }
    }

    // The coupling between two neighbouring cars was let go: the train becomes two, each of
    // which keeps coasting at whatever the whole train was doing. The half with the front of
    // the train keeps this assembly; a half of one car is a lone car again.
    public void splitBetween(TrainCar one, TrainCar other) {
        int first = cars.indexOf(one);
        int second = cars.indexOf(other);
        if (first < 0 || second < 0 || Math.abs(first - second) != 1) return;

        int cut = Math.max(first, second);

        // copy before clearing - subList is a view onto the list we are about to empty
        List<TrainCar> front = new ArrayList<>(cars.subList(0, cut));
        List<TrainCar> back = new ArrayList<>(cars.subList(cut, cars.size()));

        double inheritedSpeed = this.assemblySpeed;

        this.cars.clear();

        if (back.size() >= 2) {
            TrainAssembly split = new TrainAssembly(back);
            split.assemblySpeed = inheritedSpeed;
        } else {
            detach(back, inheritedSpeed);
        }

        if (front.size() >= 2) {
            setCars(front); // this assembly carries on as the front half
        } else {
            detach(front, inheritedSpeed);
        }
    }

    // fewer than two cars cannot be an assembly, so whatever is left goes back to being solo.
    // it keeps the train's speed in its own field so it coasts away instead of stopping dead.
    private static void detach(List<TrainCar> remnant, double inheritedSpeed) {
        for (TrainCar car : remnant) {
            // worked out before the car forgets which way round it sat in the train
            double ownSpeed = inheritedSpeed * car.getTrainFacing();

            car.setAssembly(null);
            car.speed = ownSpeed;
        }
    }

    // The train's speed for this tick, from what its locomotives' levers ask for (see the
    // driving lever in TrainCar). Every car is told how hard the brakes are on.
    public void accelerate() {
        List<TrainCar> locomotives = this.getLocomotives();
        double power = 0.0d;
        double brake = 0.0d;
        double topSpeed = 0.0d;

        // one speed limit for the whole train: after coupling up, the lowest there is
        int limit = 0;
        for (TrainCar locomotive : locomotives) {
            int own = locomotive.getSpeedLimit();
            if (own > 0 && (limit == 0 || own < limit)) limit = own;
        }

        for (TrainCar locomotive : locomotives) locomotive.setSpeedLimit(limit);

        // a train that runs by its schedule drives itself
        Autopilot pilot = Autopilot.driving(this.cars);
        if (pilot != null) pilot.drive(this.cars, this.assemblySpeed);
        else this.route.plan(Map.of());

        for (TrainCar locomotive : locomotives) {
            if (pilot == null && !locomotive.zoneStop().drive()) locomotive.easeEffort();
            // A locomotive coupled in backwards pushes the train the other way. Each pulls until
            // the train goes as fast as it can go itself, and the fastest of them goes on alone.
            double facing = locomotive.getTrainFacing();
            double pull = locomotive.getPowerAt(this.assemblySpeed * facing) * facing;
            power += pull;
            if (pull != 0.0d) topSpeed = Math.max(topSpeed, locomotive.getCruisingSpeed());
            // the brakes are on as hard as the hardest-braking locomotive asks for
            brake = Math.max(brake, locomotive.getBrake());
        }

        if (locomotives.isEmpty()) {
            // cars with no locomotive roll to a stand quickly, as a lone car does
            this.applyCoastingFriction();
        } else {
            // locomotives pulling together pull no harder than one at full power
            power = Mth.clamp(power, -1.0d, 1.0d);
            this.assemblySpeed = TrainCar.nextSpeed(this.assemblySpeed, power, brake, topSpeed);
            if (pilot != null) this.assemblySpeed = pilot.settle(this.assemblySpeed);
            else for (TrainCar locomotive : locomotives) {
                double facing = locomotive.getTrainFacing();
                this.assemblySpeed = locomotive.zoneStop().settle(this.assemblySpeed * facing) * facing;
            }
        }

        for (TrainCar car : this.cars) {
            car.setBraking(brake);
        }
    }

    public void applyCoastingFriction() {
        if (this.assemblySpeed != 0) {
            this.assemblySpeed *= TrainCar.FRICTION;
            if (Math.abs(this.assemblySpeed) < 0.01d) {
                this.assemblySpeed = 0.0d;
            }
        }
    }

    public void stopAssembly() {
        this.assemblySpeed = 0.0d;
    }

    // Tells the route what the driver is steering, and which way the train is going: toward
    // its front or toward its rear (standing, the way the driver's reverser is set). Of
    // several locomotives, the first whose driver is steering at all is the one that counts.
    private void steerRoute() {
        TrainCar driven = null;
        for (TrainCar locomotive : this.getLocomotives()) {
            if (driven == null || (driven.getSteer() == 0 && locomotive.getSteer() != 0)) driven = locomotive;
        }

        boolean towardFront = this.assemblySpeed != 0.0d ? this.assemblySpeed > 0.0d
                : driven == null || (driven.getTrainFacing() > 0.0d) != driven.isReversed();
        this.route.drive(driven == null ? 0 : driven.getSteer(), towardFront);
        this.route.forgetBehind(this.cars);
    }

    public void syncAssemblyMovement(TrainCar car, double step) {
        double ownStep = step * car.getTrainFacing();

        car.speed = ownStep;
        car.travel(ownStep);
    }

    public void tickAssembly() {
        moveAssembly();
    }

    // The assembly is rigid, so every car has to move by the EXACT same amount every tick -
    // spacing is only preserved because the steps are identical, and any tick where they differ
    // changes the coupling gap permanently. That means the step has to be agreed on BEFORE
    // anything moves: work out what each car can manage, take the most restrictive answer, then
    // apply that one step to the whole train. One blocked car stops the entire assembly.
    //
    // A train that cannot take its step whole has met something. The end of the line: the car
    // that ran off it derails, and goes on off it. A car that is in its way: the train stops against it - or, if
    // the two met too fast for couplers, derails, every car of it (see TrainCrash).
    public void moveAssembly() {
        this.accelerate();
        this.steerRoute();

        double speed = this.assemblySpeed;
        double step = speed;

        // pass 1 - decide. the most restricted car wins; nothing has moved yet.
        for (TrainCar car : this.cars) {
            step = car.clampStep(step * car.getTrainFacing()) * car.getTrainFacing();
        }

        boolean blocked = (step != speed);

        // ... and the car at the head of the train, the way it is going, runs up against a car
        // that is in its way and no further (see TrainCar.clampToCars)
        boolean held = false;
        boolean couples = false;
        TrainCar leading = null;
        TrainCar.Room room = null;
        if (step != 0.0d) {
            leading = step > 0.0d ? this.getLead() : this.getRear();
            room = leading.clampToCars(step * leading.getTrainFacing());
            double allowed = room.step() * leading.getTrainFacing();

            held = (allowed != step);
            couples = room.couples();
            step = allowed;
        }

        // pass 2 - apply the agreed step, identically, to everyone.
        for (TrainCar car : this.cars) {
            syncAssemblyMovement(car, step);
        }

        // it ran into a car, too fast for couplers: the whole train comes off the track
        if (held && room.crashes()) {
            TrainCrash.collide(new ArrayList<>(this.cars), leading, room);
            return;
        }

        // It ran off the end of the line. The car that is at the end of it derails, and the rest
        // rolls on behind it - if the train was going slower than cars can meet at. Faster, and
        // the whole train derails. Either way nothing stops dead there: see CarSlide.
        if (blocked && !held) {
            List<TrainCar> off = new ArrayList<>();
            for (TrainCar car : this.cars) {
                // (the cars that can go no further the way the train was going)
                double further = Math.signum(speed) * car.getTrainFacing() * 1.0e-3d;
                if (car.clampStep(further) != further) off.add(car);
            }

            if (!off.isEmpty()) {
                boolean all = Math.abs(speed) > TrainCar.COUPLING_SPEED_LIMIT;
                // (what is left of the train keeps its speed)
                TrainCrash.runOff(all ? new ArrayList<>(this.cars) : off, off.get(0), speed, speed - step);
                return;
            }
        }

        // Stopped short of the end of the line by a car that stands there: the train stops. A
        // train held up by a car it cannot couple to goes no faster than that car does.
        if (blocked) {
            stopAssembly();
        } else if (held && !couples) {
            this.assemblySpeed = step;
        }

        // a curve that is too tight for how fast it goes throws it off the track
        CurveDerail.check(this.cars, step);
    }
}


