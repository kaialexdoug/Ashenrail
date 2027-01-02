package com.ashenlight.ashenrail;

import net.minecraft.util.Mth;

// How a train comes to rest on an exact spot, without a jolt: it pulls for as long as it can, then brakes
// just as hard as it takes. ZoneStop stops trains like this for their drivers, and Autopilot at stations.
//
// How hard that is it finds out by trying: it works out, tick by tick and with the very rules the train
// rolls by (TrainCar.nextSpeed), where the train would stop. All speeds here are positive, in blocks per
// tick, the way the train is going.
final class Approach {
    // How hard it brakes, as a part of all there is, when it can choose. Once it brakes it does not pull
    // again, unless braking as little as EASY would do.
    static final double COMFORTABLE = 0.7d;
    private static final double EASY = 0.4d;
    // it brakes less and less below this speed, in blocks per tick, down to this part at a stand
    private static final double SOFT_BELOW = 0.12d, SOFTEST = 0.35d;

    // no train takes longer than this to stop, in ticks
    private static final int LONGEST_STOP = 3000;

    // nearer than this it is there; and the last bit, when it is that slow, it creeps, in blocks (per tick)
    static final double THERE = 1.0e-3d;
    private static final double LAST_BIT = 0.02d, SLOW = 0.01d, CREEPS = 0.004d;

    private boolean braking = false;

    // for another spot
    void begin() {
        this.braking = false;
    }

    // The effort for this tick. effort: what it was; pull: what it is to be while the train need not brake
    // yet; top: the fastest the train is pulled.
    double effort(double speed, double effort, double pull, double top, double distance) {
        double more = TrainCar.eased(effort, pull);
        double faster = nextSpeed(speed, more, top);

        this.braking = stoppingDistance(faster, more, this.braking ? EASY : COMFORTABLE, top) > distance - faster;
        if (!this.braking) return more;

        // as hard as it takes to stop right there
        double least = 0.0d, most = 1.0d;
        for (int i = 0; i < 30; i++) {
            double brake = (least + most) / 2.0d;
            if (stoppingDistance(speed, effort, brake, top) > distance) least = brake;
            else most = brake;
        }
        return TrainCar.eased(effort, -most * softness(speed));
    }

    // Called with the speed the train has after this tick's pulling or braking: the last step of the way is
    // exactly as long as what is left.
    static double settle(double speed, double distance) {
        if (distance < THERE) return 0.0d;
        if (speed >= distance) return distance;
        if (distance < LAST_BIT && speed < SLOW) return Math.min(distance, Math.max(speed, CREEPS));
        return speed;
    }

    private static double softness(double speed) {
        return Mth.clamp(SOFTEST + (1.0d - SOFTEST) * speed / SOFT_BELOW, SOFTEST, 1.0d);
    }

    // (the same as the train will do: see TrainCar.getPowerAt and getBrake)
    static double nextSpeed(double speed, double effort, double top) {
        return TrainCar.nextSpeed(speed, effort > 0.0d && speed <= top ? effort : 0.0d, Math.max(0.0d, -effort), top);
    }

    // how far a train goes until it stands, if it brakes this hard from now on
    static double stoppingDistance(double speed, double effort, double brake, double top) {
        double gone = 0.0d;
        for (int tick = 0; tick < LONGEST_STOP; tick++) {
            effort = TrainCar.eased(effort, -brake * softness(speed));
            speed = nextSpeed(speed, effort, top);
            if (speed <= 0.0d) break;
            gone += speed;
        }
        return gone;
    }
}
