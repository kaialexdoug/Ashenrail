package com.ashenlight.ashenrail;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// Trains that take a curve too fast. Server only, but for the speed that is safe.
//
// A car in a curve is thrown outward: by its speed squared, over the radius of the curve. Up to a
// point its own weight holds it on the rails. Over that it goes over, toward the side it leans to,
// and slides off the track on its side (see TrainCrash.tipOver). Where that point is, is one number
// in the settings (CommonConfig.CURVE_SPEED): the fastest that a car can go round a curve of
// MEASURED_AT blocks' radius. All other curves follow from that one: half the radius takes a speed
// 0.71 times as fast, twice the radius one 1.41 times as fast.
public final class CurveDerail {

    private CurveDerail() {}

    public static final double MEASURED_AT = 10.0d;

    // A car does not go over at once. In a tick it goes this much of the way, where it is only just
    // too fast, and this much more for every time its own limit that it is thrown outward with; at
    // most MOST_A_TICK of it. So it takes half a second at most, and a tenth where it is far too fast.
    private static final double LEAST_A_TICK = 0.09d;
    private static final double MORE_A_TICK = 0.08d;
    private static final double MOST_A_TICK = 0.5d;
    // what it comes back of that in a tick in which it is not too fast
    private static final double BACK_A_TICK = 0.1d;

    // how far to each side of a car the track is looked at, to see which way it turns, in blocks
    private static final double LOOK = 0.25d;

    // The fastest a car can go round a curve of this radius (in blocks) and stay on the rails, in
    // blocks per tick. Infinitely fast on straight track, and everywhere if the setting is 0.
    // (Anything that drives a train by itself has to keep to this.)
    public static double safeSpeed(double radius) {
        int limit = CommonConfig.CURVE_SPEED.get();
        if (limit <= 0 || Double.isInfinite(radius)) return Double.POSITIVE_INFINITY;
        return limit * TrainCar.KMH * Math.sqrt(radius / MEASURED_AT);
    }

    // Called once the cars of a train (or a car by itself) have taken their step for this tick,
    // at `speed` blocks per tick (positive = toward the front of the train). If one of them has gone
    // over, every car that is too fast for its piece of track goes with it, and the rest of the train
    // is derailed where it stands. Returns whether that is so.
    public static boolean check(List<TrainCar> cars, double speed) {
        List<TrainCar> tooFast = new ArrayList<>();
        boolean goes = false;

        for (TrainCar car : cars) {
            // (1: as much as it can take)
            double thrown = Math.pow(speed / safeSpeed(car.getTrackRadius()), 2.0d);
            if (thrown <= 1.0d) {
                car.goingOver = Math.max(0.0d, car.goingOver - BACK_A_TICK);
                continue;
            }
            tooFast.add(car);
            car.goingOver += Math.min(MOST_A_TICK, LEAST_A_TICK + (thrown - 1.0d) * MORE_A_TICK);
            goes |= car.goingOver >= 1.0d;
        }

        if (goes) TrainCrash.tipOver(new ArrayList<>(cars), tooFast, speed);
        return goes;
    }

    // which side of a car is the outside of the curve it is in: 1 its left, -1 its right
    static int outside(TrainCar car) {
        TrackEdge edge = car.getCurrentEdge();
        double at = car.getDistanceAlongEdge();
        // the track turns toward the inside, whichever way one goes along it
        Vec3 inside = edge.tangentAt(Math.min(edge.length, at + LOOK)).subtract(edge.tangentAt(Math.max(0.0d, at - LOOK)));
        return inside.dot(CarCollision.left(CarCollision.forward(car))) > 0.0d ? -1 : 1;
    }
}
