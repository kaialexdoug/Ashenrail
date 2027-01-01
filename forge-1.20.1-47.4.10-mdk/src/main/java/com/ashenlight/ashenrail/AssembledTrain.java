package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The train that stands on the plates of a train assembler, as the assembler sees it: its cars from the
// front, which is on the plates, to the rear, which is somewhere behind them. Server only.
//
//   cars     - from front to rear. Empty: there is no train there
//   noses    - for each car, whether its nose points toward the front
//   inPlace  - whether the front car stands on the plates, and no car of the train beyond them
public record AssembledTrain(List<TrainCar> cars, List<Boolean> noses, boolean inPlace) {
    static final AssembledTrain NONE = new AssembledTrain(List.of(), List.of(), true);

    public static AssembledTrain on(Level level, AssemblyTrack track) {
        List<TrainCar> there = track.carsOn(level);
        there.removeIf(car -> !car.onEdge() || car.isDerailed());

        TrainCar nearest = null;
        for (TrainCar car : there) {
            if (nearest == null || car.position().distanceToSqr(track.middle()) < nearest.position().distanceToSqr(track.middle())) nearest = car;
        }
        if (nearest == null) return NONE;

        // which end of its train is the one toward the arrows
        boolean nose = CarCollision.forward(nearest).dot(track.headingNear(nearest.position())) >= 0.0d;
        boolean sameWay = nose == nearest.getTrainFacing() > 0.0d;

        List<TrainCar> cars = new ArrayList<>(nearest.getGroupCars());
        if (!sameWay) Collections.reverse(cars);
        List<Boolean> noses = new ArrayList<>();
        for (TrainCar car : cars) noses.add(car.getTrainFacing() > 0.0d == sameWay);

        return new AssembledTrain(cars, noses, there.contains(cars.get(0)));
    }

    public boolean isMoving() {
        for (TrainCar car : this.cars) {
            if (car.speed != 0.0d) return true;
        }
        return false;
    }

    public String getName() {
        return this.cars.isEmpty() ? "" : this.cars.get(0).getTrainName();
    }

    // which one of them has this entity id, or -1
    public int indexOf(int entity) {
        for (int i = 0; i < this.cars.size(); i++) {
            if (this.cars.get(i).getId() == entity) return i;
        }
        return -1;
    }

    // ---- changing it --------------------------------------------------------------------------

    public AssembledTrain with(TrainCar car) {
        List<TrainCar> cars = new ArrayList<>(this.cars);
        List<Boolean> noses = new ArrayList<>(this.noses);
        cars.add(car);
        noses.add(true);
        return new AssembledTrain(cars, noses, this.inPlace);
    }

    public AssembledTrain without(int index) {
        List<TrainCar> cars = new ArrayList<>(this.cars);
        List<Boolean> noses = new ArrayList<>(this.noses);
        cars.remove(index);
        noses.remove(index);
        return new AssembledTrain(cars, noses, this.inPlace);
    }

    public AssembledTrain swapped(int one, int other) {
        List<TrainCar> cars = new ArrayList<>(this.cars);
        List<Boolean> noses = new ArrayList<>(this.noses);
        Collections.swap(cars, one, other);
        Collections.swap(noses, one, other);
        return new AssembledTrain(cars, noses, this.inPlace);
    }

    // The places its cars stand in when they are lined up behind the plates, or null if there is no room
    // for that. `own`: the cars that stand there now and will not be in the way.
    public Line lineUp(Level level, AssemblyTrack track, List<TrainCar> own, boolean lastIsNew) {
        Line line = Line.behind(level, track, own);
        if (line == null) return null;
        for (int i = 0; i < this.cars.size(); i++) {
            if (!line.add(this.cars.get(i).getCarLength(), lastIsNew && i == this.cars.size() - 1)) return null;
        }
        return line;
    }

    // puts them there, coupled to each other
    public void take(Line line) {
        TrainCar.lineUp(this.cars, line.places, this.noses, line.way);
    }

    // ---- standing in line -----------------------------------------------------------------------

    // The places of cars that stand one behind the other, coupler to coupler, from the plates back: the
    // middle of the first car is on the middle of the plates.
    public static final class Line {
        private static final double NEARLY = 0.01d;

        private final Level level;
        private final TrackGraph graph;
        private final List<TrainCar> own;
        // the way it lies across junctions: the way the train that stands there does
        private final TrackRoute way = new TrackRoute();
        private final List<TrackCursor> places = new ArrayList<>();
        // the middle of the last car, and how far from there its coupler reaches back
        private TrackCursor at;
        private double reach = 0.0d;

        private Line(Level level, TrackGraph graph, List<TrainCar> own, TrackEdge edge, double distance, boolean facingNodeB) {
            this.level = level;
            this.graph = graph;
            this.own = own;
            if (!own.isEmpty()) this.way.copyFrom(own.get(0).route());
            this.way.drive(0, true);
            this.at = this.cursor(edge, distance, facingNodeB);
        }

        static Line behind(Level level, AssemblyTrack track, List<TrainCar> own) {
            TrackGraph graph = TrackGraph.get(level);
            TrackEdge edge = track.edge(level);
            return graph == null || edge == null ? null
                    : new Line(level, graph, own, edge, edge.project(track.middle()), track.facesNodeB(edge));
        }

        // puts a new car into the world, at the last place of the line
        public void spawn(TrainCar car) {
            TrackCursor place = this.places.get(this.places.size() - 1);
            car.spawnOnEdge(place.edge, place.edge.positionAt(place.distance), place.facingNodeB);
            this.level.addFreshEntity(car);
        }

        // the same line, to try something behind it
        public Line copy() {
            Line line = new Line(this.level, this.graph, this.own, this.at.edge, this.at.distance, this.at.facingNodeB);
            line.way.copyFrom(this.way);
            line.places.addAll(this.places);
            line.reach = this.reach;
            return line;
        }

        private TrackCursor cursor(TrackEdge edge, double distance, boolean facingNodeB) {
            return new TrackCursor(edge, distance, facingNodeB).follow(this.way, true);
        }

        // Puts a car this long behind the last one. False if there is no room for it: no track under its
        // middle - or, for a car that is new, under any of it - or something else that stands there.
        public boolean add(double length, boolean isNew) {
            double half = length / 2.0d, coupler = half + TrainCar.COUPLER_GAP / 2.0d;

            if (!this.places.isEmpty()) {
                double step = this.reach + coupler;
                this.at.remember();
                if (this.at.advance(this.graph, -step) > -step + NEARLY) return false;
            }
            if (isNew) {
                if (this.cursor(this.at.edge, this.at.distance, this.at.facingNodeB).advance(this.graph, -half) > -half + NEARLY) return false;
                if (this.cursor(this.at.edge, this.at.distance, this.at.facingNodeB).advance(this.graph, half) < half - NEARLY) return false;
            }

            TrackCursor place = this.cursor(this.at.edge, this.at.distance, this.at.facingNodeB);
            if (this.isTaken(place, length, coupler)) return false;

            this.places.add(place);
            this.reach = coupler;
            return true;
        }

        // whether some other car is in the way of one that stands there
        private boolean isTaken(TrackCursor place, double length, double coupler) {
            Vec3 middle = place.edge.positionAt(place.distance), along = place.edge.tangentAt(place.distance);
            if (!this.level.isLoaded(BlockPos.containing(middle))) return true;

            for (TrainCar other : this.level.getEntitiesOfClass(TrainCar.class, new AABB(middle, middle).inflate(8.0d, 2.0d, 8.0d))) {
                if (this.own.contains(other)) continue;

                // on the same line: closer than the two couplers allow
                double apart = coupler + other.getCouplerReach();
                if (other.onEdge() && (this.isWithin(place, true, other, apart) || this.isWithin(place, false, other, apart))) return true;
                // on another one, or beside the track
                if (overlap(middle, along, length, 1.5d, other)) return true;
            }
            return false;
        }

        // whether, walking the track from a place, the middle of another car is met before `apart` blocks
        private boolean isWithin(TrackCursor place, boolean ahead, TrainCar other, double apart) {
            TrackCursor cursor = this.cursor(place.edge, place.distance, place.facingNodeB);
            double walked = 0.0d;
            for (int hop = 0; hop < 16 && walked < apart; hop++) {
                if (cursor.edge.getTrainCars().contains(other)) {
                    double gap = (other.getDistanceAlongEdge() - cursor.distance) * (cursor.headsTowardB(ahead) ? 1.0d : -1.0d);
                    if (gap >= 0.0d) return walked + gap < apart - TrainCar.TOUCHING;
                }
                walked += cursor.room(ahead);
                if (!cursor.cross(this.graph, ahead)) break;
            }
            return false;
        }

        // whether a car that is there (seen from above) and another one stand in each other
        private static boolean overlap(Vec3 middle, Vec3 along, double length, double width, TrainCar other) {
            Vec3 ahead = new Vec3(along.x, 0.0d, along.z).normalize(), forward = CarCollision.forward(other);
            Vec3 aside = CarCollision.left(ahead), left = CarCollision.left(forward);
            Vec3 between = new Vec3(other.getX() - middle.x, 0.0d, other.getZ() - middle.z);

            // (they do not if there is a line between them along a side of one of the two)
            for (Vec3 way : List.of(ahead, aside, forward, left)) {
                double reach = (Math.abs(ahead.dot(way)) * length + Math.abs(aside.dot(way)) * width
                        + Math.abs(forward.dot(way)) * other.getCarLength() + Math.abs(left.dot(way)) * other.getCarWidth()) / 2.0d;
                if (Math.abs(between.dot(way)) >= reach - 0.05d) return false;
            }
            return true;
        }
    }
}
