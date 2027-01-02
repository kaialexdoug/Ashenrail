package com.ashenlight.ashenrail;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// How a train stops by itself on the plates of a train assembler, and on the plate of a station. Every
// locomotive has one of these, on the server, and it does something only while someone drives that
// locomotive.
//
// It looks along the track ahead, the way the train is going, for the next plate of a station, or plates of
// an assembler that point that way too, and tells the driver how far off they are (see ZoneHud): in yellow
// while the train can still stop on them, in red once it is too fast for that. While the driver holds the
// key for it and the train can stop, it has the lever: it pulls for as long as it can, then brakes just as
// hard as it takes, and the middle of the car that goes first comes to rest on the middle of the plates.
//
// (How hard that is: see Approach.)
public final class ZoneStop {
    // what the driver is told
    public static final byte NONE = 0, IN_REACH = 1, TOO_FAST = 2, OCCUPIED = 3;

    // From how far off the plates are seen, in blocks. A train that is so fast that it would be too late
    // by then sees them sooner: this many ticks before it has to brake.
    private static final double RANGE = 50.0d;
    private static final double AHEAD_OF_TIME = 60.0d;

    private final TrainCar locomotive;
    // who is holding the key
    private Entity holder = null;
    // whether it has the lever
    private boolean driving = false;
    private final Approach approach = new Approach();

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

        double least = Approach.stoppingDistance(speed, effort, 1.0d, top);
        Zone zone = this.find(Math.max(RANGE, least + speed * AHEAD_OF_TIME));
        if (zone == null) return this.rest(NONE, 0.0d);
        this.distance = zone.distance;

        // on the plates: it stays there while the key is held
        if (zone.distance < Approach.THERE && (speed == 0.0d || this.driving)) {
            if (!this.driving || this.holder == null) return this.rest(NONE, 0.0d);
            car.tellZone(NONE, 0.0d);
            car.driveAt(0.0d);
            return true;
        }

        boolean canStop = this.driving || least <= zone.distance;
        byte notice = zone.occupied ? OCCUPIED : canStop ? IN_REACH : TOO_FAST;
        if (this.holder == null || notice != IN_REACH) {
            // (a train that stands is told nothing, until its driver asks for it)
            this.driving = false;
            car.tellZone(this.holder == null && speed == 0.0d ? NONE : notice, zone.distance, zone.station);
            return false;
        }
        car.tellZone(notice, zone.distance, zone.station);

        if (!this.driving) {
            this.driving = true;
            this.approach.begin();
            // (the other locomotives of the train do not pull against it)
            for (TrainCar other : car.getGroupCars()) {
                if (other != car && other.isLocomotive()) other.setLever(0);
            }
        }
        // pulling is no use with no power, or with the reverser set the other way
        boolean pulls = car.isPowered() && this.noseFirst != car.isReversed();
        car.driveAt(this.approach.effort(speed, effort, pulls ? 1.0d : 0.0d, top, this.distance));
        return true;
    }

    private boolean rest(byte notice, double distance) {
        this.driving = false;
        this.locomotive.tellZone(notice, distance);
        return false;
    }

    // called with the speed the train has after this tick's pulling or braking, in the locomotive's own terms
    double settle(double speed) {
        if (!this.driving) return speed;
        double way = this.noseFirst ? 1.0d : -1.0d;
        return Approach.settle(speed * way, this.distance) * way;
    }

    // ---- the plates ahead -------------------------------------------------------------------------

    // how far the middle of the car that goes first is from the middle of the plates, along the track, and
    // whether a car is in the way there, or on the way there; and the station's name, if it is one
    private record Zone(double distance, boolean occupied, Component station) {}

    // Plates, and where they are on their piece of track. An assembler's (track) point one way: to its end B, or
    // not. A station's can be come to both ways.
    private record Plates(double distance, AssemblyTrack track, boolean towardB, Station station) {}

    // the next plates within `range` blocks that the train can stop on the way it goes, or null
    private Zone find(double range) {
        Level level = this.locomotive.level();

        // the car at the head of the train, the way it is going
        List<TrainCar> cars = this.locomotive.getGroupCars();
        boolean towardFront = this.noseFirst == this.locomotive.getTrainFacing() > 0.0d;
        TrainCar first = towardFront ? cars.get(0) : cars.get(cars.size() - 1);
        boolean forward = towardFront == first.getTrainFacing() > 0.0d;

        // the plates around, by the track they are on
        TrackGraph graph = TrackGraph.get(level);
        Map<TrackEdge, List<Plates>> plates = new HashMap<>();
        Vec3 here = first.position();
        for (TrainAssemblerBlockEntity assembler : TrainAssemblerBlockEntity.loaded(level)) {
            AssemblyTrack track = assembler.getTrack();
            if (track == null || track.middle().distanceToSqr(here) > range * range) continue;
            TrackEdge edge = track.edge(level);
            if (edge == null) continue;
            plates.computeIfAbsent(edge, one -> new ArrayList<>()).add(new Plates(edge.project(track.middle()), track, track.facesNodeB(edge), null));
        }
        for (Station station : Stations.get(level).all()) {
            if (station.place().distanceToSqr(here) > range * range) continue;
            TrackEdge edge = station.spot().edge(graph);
            if (edge == null) continue;
            plates.computeIfAbsent(edge, one -> new ArrayList<>()).add(new Plates(edge.project(station.place()), null, false, station));
        }
        if (plates.isEmpty()) return null;

        // Along the track, the way the train will take. It is followed a little further than the plates:
        // a car that stands beyond them can reach over them.
        TrackRoute way = new TrackRoute();
        way.copyFrom(first.route());
        TrackCursor cursor = first.cursor(way);

        double walked = 0.0d, found = Double.POSITIVE_INFINITY, blocked = Double.POSITIVE_INFINITY;
        Plates next = null;
        for (int hop = 0; hop < 64 && walked <= Math.min(range, found + AssemblyTrack.LENGTH * 2); hop++) {
            boolean towardB = cursor.headsTowardB(forward);
            double sign = towardB ? 1.0d : -1.0d;

            // (of several on the same piece of track, the one that is met first)
            if (next == null) {
                for (Plates these : plates.getOrDefault(cursor.edge, List.of())) {
                    double gap = (these.distance - cursor.distance) * sign;
                    if (these.track != null && these.towardB != towardB || gap <= -Approach.THERE || walked + gap >= found) continue;
                    found = walked + Math.max(0.0d, gap);
                    next = these;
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
        if (next == null || found > range) return null;

        boolean occupied = blocked < found - TrainCar.TOUCHING;
        if (next.track != null) for (TrainCar there : next.track.carsOn(level)) occupied |= there.isLoose();
        return new Zone(found, occupied, next.station == null ? Component.empty() : next.station.title());
    }
}
