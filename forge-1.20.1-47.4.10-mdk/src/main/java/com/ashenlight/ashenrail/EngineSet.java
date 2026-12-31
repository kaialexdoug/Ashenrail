package com.ashenlight.ashenrail;

// The recordings that make up one engine sound, taken from the Train Sounds mod.
//
// A set has loops for accelerating and for decelerating, each recorded at a different speed,
// and one loop for holding a constant speed. The files are in sounds/engine/[set].
//
// volume: how loud the set plays at the normal Engine Volume setting. 1 is the sound files at
// full volume, which is the most the game can play.
public record EngineSet(Loops accelerate, Loops decelerate, String constantSound, double constantGain, double lowPitchLoss, Pitch pitch, float volume) {

    // how the constant-speed loop is pitched: with the speed scale, with the accelerating
    // loops' tone, or hardly at all (a diesel engine holds its note at a steady speed)
    public enum Pitch { SPEED, TONE, DIESEL }

    // at:   where on the speed scale each loop belongs (see position); 1 is top speed
    // tone: how high the motor is in that loop, compared with the constant loop.
    //       0 = never re-pitch this loop
    public record Loops(String path, double[] at, double[] tone) {

        public String sound(int index) {
            return path + (index + 1);
        }

        // the motor tone at a place on the speed scale
        public double toneAt(double position) {
            int last = at.length - 1;
            if (tone[last] <= 0) return 0;
            if (position >= at[last]) return tone[last] * position / at[last];
            int i = last - 1;
            while (i > 0 && (at[i] > position)) i--;
            if (tone[i] <= 0) return tone[i + 1] * Math.max(position, at[i]) / at[i + 1];
            double x = Math.max(0, (position - at[i]) / (at[i + 1] - at[i]));
            return tone[i] * Math.pow(tone[i + 1] / tone[i], x);
        }

        // how to pitch a loop so that its motor plays the given tone
        public double pitch(int index, double wantedTone) {
            return tone[index] <= 0 || wantedTone <= 0 ? 1 : wantedTone / tone[index];
        }
    }

    // A recorded cruise loop gets quieter when it is pitched down for a slower train; this
    // makes up for it. lowPitchLoss says by how much (0 = not at all).
    public double constantGain(double position) {
        return pitch == Pitch.SPEED ? constantGain * Math.pow(Math.max(0.5, Math.min(1, position)), -lowPitchLoss) : constantGain;
    }

    public double constantPitch(double position) {
        return switch (pitch) {
            case SPEED -> position;
            case TONE -> accelerate.toneAt(position);
            case DIESEL -> 0.85 + 0.15 * position;
        };
    }

    // Turns a speed into a place on the speed scale, 0 (standing) to 1 (top speed). Trains
    // here gain speed much faster than real ones; this spreads out the low speeds so that they
    // aren't rushed through.
    public static double position(double speed, double topSpeed) {
        return Math.min(1.35, Math.pow(Math.max(0, speed) / Math.max(0.05, topSpeed), 0.6));
    }

    // recordings from the Joetsu line: the electric locomotive's motors
    public static final EngineSet JOETSU = new EngineSet(
            new Loops("engine/joetsu/accelerate_",
                    new double[]{0.141, 0.163, 0.187, 0.215, 0.247, 0.284, 0.327, 0.376, 0.432, 0.497, 0.572, 0.658, 0.756, 0.87, 1},
                    new double[]{0, 0, 0, 0, 0, 0, 0.327, 0.376, 0.432, 0.497, 0.572, 0.658, 0.756, 0.87, 1}),
            new Loops("engine/joetsu/decelerate_",
                    new double[]{0.284, 0.327, 0.376, 0.432, 0.497, 0.572, 0.658, 0.756, 0.87, 1},
                    new double[]{0, 0.327, 0.376, 0.432, 0.497, 0.572, 0.658, 0.756, 0.87, 1}),
            "engine/joetsu/constant", 1, 0.3, Pitch.SPEED, 0.85f);

    // a diesel railcar of the Suigun line: the diesel locomotive's engine. (Its tone falls
    // back twice on the way up, where the railcar changes gear. Its decelerating loops are
    // never re-pitched.)
    public static final EngineSet SUIGUN = new EngineSet(
            new Loops("engine/suigun/accelerate_",
                    new double[]{0.168, 0.398, 0.463, 0.528, 0.667, 0.73, 0.824, 0.89, 0.948, 0.967, 1},
                    new double[]{0.433, 0.524, 0.653, 0.909, 0.977, 0.698, 0.775, 0.896, 1.001, 0.711, 0.794}),
            new Loops("engine/suigun/decelerate_",
                    new double[]{0.145, 0.327, 0.456, 0.564, 0.66, 0.747, 0.828, 0.904, 0.976},
                    new double[]{0, 0, 0, 0, 0, 0, 0, 0, 0}),
            "engine/suigun/constant", 1, 0, Pitch.DIESEL, 0.5f);
}
