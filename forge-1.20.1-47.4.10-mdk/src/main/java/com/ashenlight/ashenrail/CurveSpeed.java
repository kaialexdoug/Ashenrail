package com.ashenlight.ashenrail;

// How fast a train on a schedule goes through a curve (see Autopilot). Server only.
public final class CurveSpeed {
    // how hard a curve may push to the side for the ride to be a smooth one, in blocks per tick per tick
    // (2.4 meters per second per second)
    private static final double GENTLE_PUSH = 0.006d;
    // and how near it may come to the speed that throws a train off the track (see CurveDerail)
    private static final double PART_OF_SAFE = 0.6d;

    private CurveSpeed() {}

    // in blocks per tick. radius: of the track, in blocks; straight track has an infinite one
    public static double smooth(double radius) {
        return Math.min(Math.sqrt(GENTLE_PUSH * radius), PART_OF_SAFE * CurveDerail.safeSpeed(radius));
    }
}
