package com.ashenlight.ashenrail;

import java.util.ArrayList;
import java.util.List;

// Decides, once per tick, which engine loops are heard and how loud and how high they are.
// Nothing in here touches Minecraft: EngineSounds feeds it how far the locomotive moved and
// plays the result. Taken from the Train Sounds mod.
//
// The two loops nearest to the current speed are blended, and re-pitched so that their motor
// tones meet; the accelerating, constant and decelerating sounds are blended the same way when
// the locomotive changes what it is doing. All blends keep the total loudness level.
//
// The motors are heard only while they work - while the lever is on power or on the brake. A
// locomotive that rolls along with its lever on neutral is silent.
public final class EngineMix {

    // one loop that should be playing right now
    public static final class Voice {
        public final String sound;
        public float gain;
        public float pitch = 1;
        int idleTicks = 0;

        Voice(String sound) {
            this.sound = sound;
        }
    }

    private enum Mode { ACCELERATE, CONSTANT, DECELERATE }

    // Speed is averaged over 6 ticks, and speeding up or slowing down is read from the trend of
    // the last 8 groups of 3 ticks
    private static final int WINDOW = 6;
    private static final int GROUP = 3;
    private static final int GROUPS = 8;
    // Below this speed (blocks per tick) the locomotive counts as standing
    private static final double MOVING_SPEED = 0.01;
    // Share of the normal acceleration that counts as speeding up or slowing down, and as having stopped doing so
    private static final double CHANGE_ON = 0.4;
    private static final double CHANGE_OFF = 0.28;
    // Jerky movement needs a clearer change: this many times the uncertainty of the trend, up to this share
    private static final double NOISE_FACTOR = 3;
    private static final double CHANGE_MAX = 0.65;
    // How many ticks in a row a change must last before the sound follows it
    private static final int MODE_DELAY = 3;
    // Blend times, in ticks
    private static final double MODE_BLEND = 16;
    private static final double START_FADE = 10;
    private static final double STOP_FADE = 12;
    // Motors that start to pull at this share of top speed or more have nothing left to speed
    // up to: they come in with the constant sound
    private static final double NEAR_TOP_SPEED = 0.95;
    // How quickly the sound follows the measured speed (smooths out pitch wobble), and its limit per tick
    private static final double FOLLOW = 0.25;
    private static final double MAX_FOLLOW_STEP = 0.01;
    // A loop that has been silent for this long is stopped
    private static final int IDLE_LIMIT = 30;

    private final EngineSet set;
    private final double[] recent = new double[GROUP * GROUPS];

    private Mode mode = Mode.ACCELERATE;
    private Mode candidate = Mode.ACCELERATE;
    private int candidateTicks = 0;
    // ticks left in which the sound it came in with is kept, whatever the speed seems to do
    private int settling = 0;
    private double accelerating = 1, constant = 0, decelerating = 0;
    private double master = 0;
    private double speed = 0;
    private double acceleration = 0;
    private double uncertainty = 0;
    private double position = 0;

    private final List<Voice> voices = new ArrayList<>();

    public EngineMix(EngineSet set) {
        this.set = set;
    }

    public List<Voice> voices() {
        return voices;
    }

    // how much of the engine is heard right now: 0 silent, 1 all there
    public double level() {
        return master;
    }

    // The locomotive has only now come into sight, and is moving already: it is heard as if it had been all
    // along, and not as if it had just set off. The same as in tick is told.
    public void begin(double distance, double topSpeed, int drive) {
        if (distance < MOVING_SPEED) return;
        java.util.Arrays.fill(recent, distance);
        position = EngineSet.position(distance, topSpeed);
        startWith(drive < 0 ? Mode.DECELERATE : Mode.CONSTANT);
        if (drive != 0) master = 1;
    }

    // distance:           blocks the locomotive moved along the track this tick
    // topSpeed:           its top speed, blocks per tick
    // normalAcceleration: how fast it changes speed, blocks per tick per tick
    // drive:              what its lever asks of the motors: 1 power, -1 brake, 0 nothing
    public void tick(double distance, double topSpeed, double normalAcceleration, int drive) {
        measure(distance);
        boolean moving = speed >= MOVING_SPEED;
        boolean working = moving && drive != 0;
        if (working && master <= 0) {
            // Out of silence there is nothing to blend from: it comes in with the sound that
            // fits what the lever has just asked for. The speed cannot show that yet, so the
            // sound is kept until it can.
            if (drive < 0) startWith(Mode.DECELERATE);
            else startWith(speed < topSpeed * NEAR_TOP_SPEED ? Mode.ACCELERATE : Mode.CONSTANT);
            settling = recent.length;
        }
        updateMode(moving, normalAcceleration);

        if (working) master = Math.min(1, master + 1 / START_FADE);
        else master = Math.max(0, master - 1 / STOP_FADE);

        accelerating = approach(accelerating, mode == Mode.ACCELERATE ? 1 : 0, 1 / MODE_BLEND);
        constant = approach(constant, mode == Mode.CONSTANT ? 1 : 0, 1 / MODE_BLEND);
        decelerating = approach(decelerating, mode == Mode.DECELERATE ? 1 : 0, 1 / MODE_BLEND);
        double total = accelerating + constant + decelerating;

        for (Voice voice : voices) voice.gain = 0;
        double step = (EngineSet.position(speed, topSpeed) - position) * FOLLOW;
        position += Math.max(-MAX_FOLLOW_STEP, Math.min(MAX_FOLLOW_STEP, step));
        blend(set.accelerate(), position, master * Math.sqrt(accelerating / total));
        blend(set.decelerate(), position, master * Math.sqrt(decelerating / total));
        double constantGain = master * Math.sqrt(constant / total);
        if (constantGain > 0) {
            use(set.constantSound(), constantGain * set.constantGain(position), set.constantPitch(position));
        }

        voices.removeIf(voice -> {
            voice.idleTicks = voice.gain > 0 ? 0 : voice.idleTicks + 1;
            return voice.idleTicks > IDLE_LIMIT;
        });
    }

    private void measure(double distance) {
        System.arraycopy(recent, 1, recent, 0, recent.length - 1);
        recent[recent.length - 1] = distance;

        double now = 0;
        for (int i = recent.length - WINDOW; i < recent.length; i++) now += recent[i];
        speed = now / WINDOW;

        // Straight line through the average speed of each group
        double[] group = new double[GROUPS];
        double mean = 0;
        for (int i = 0; i < recent.length; i++) group[i / GROUP] += recent[i] / GROUP;
        for (double g : group) mean += g / GROUPS;
        double middle = (GROUPS - 1) / 2.0, spread = 0, slope = 0, error = 0;
        for (int i = 0; i < GROUPS; i++) {
            slope += (i - middle) * (group[i] - mean);
            spread += (i - middle) * (i - middle);
        }
        slope /= spread;
        for (int i = 0; i < GROUPS; i++) {
            double off = group[i] - mean - slope * (i - middle);
            error += off * off;
        }
        acceleration = slope / GROUP;
        uncertainty = Math.sqrt(error / (GROUPS - 2) / spread) / GROUP;
    }

    private void updateMode(boolean moving, double normalAcceleration) {
        if (!moving) {
            // Fade out with the sound it has; the next departure begins with the accelerating sound
            if (master <= 0) {
                startWith(Mode.ACCELERATE);
                position = 0;
            }
            return;
        }
        if (settling > 0) {
            settling--;
            candidate = mode;
            candidateTicks = 0;
            return;
        }
        double noise = Math.min(uncertainty * NOISE_FACTOR, normalAcceleration * CHANGE_MAX);
        double on = Math.max(noise, normalAcceleration * CHANGE_ON), off = normalAcceleration * CHANGE_OFF;
        Mode wanted;
        if (acceleration > (mode == Mode.ACCELERATE ? off : on)) wanted = Mode.ACCELERATE;
        else if (acceleration < -(mode == Mode.DECELERATE ? off : on)) wanted = Mode.DECELERATE;
        else wanted = Mode.CONSTANT;

        if (wanted == mode) {
            candidateTicks = 0;
            candidate = mode;
        } else if (wanted != candidate) {
            candidate = wanted;
            candidateTicks = 1;
        } else if (++candidateTicks >= MODE_DELAY) {
            mode = wanted;
            candidateTicks = 0;
        }
    }

    private void startWith(Mode start) {
        mode = candidate = start;
        candidateTicks = 0;
        settling = 0;
        accelerating = start == Mode.ACCELERATE ? 1 : 0;
        constant = start == Mode.CONSTANT ? 1 : 0;
        decelerating = start == Mode.DECELERATE ? 1 : 0;
    }

    // blends the two loops on either side of the current speed
    private void blend(EngineSet.Loops loops, double position, double gain) {
        if (gain <= 0) return;
        double[] at = loops.at();
        int last = at.length - 1;
        double tone = loops.toneAt(position);
        if (position <= at[0]) {
            use(loops.sound(0), gain, loops.pitch(0, tone));
        } else if (position >= at[last]) {
            use(loops.sound(last), gain, loops.pitch(last, tone));
        } else {
            int i = 0;
            while (position >= at[i + 1]) i++;
            double x = (position - at[i]) / (at[i + 1] - at[i]) * Math.PI / 2;
            use(loops.sound(i), gain * Math.cos(x), loops.pitch(i, tone));
            use(loops.sound(i + 1), gain * Math.sin(x), loops.pitch(i + 1, tone));
        }
    }

    private void use(String sound, double gain, double pitch) {
        Voice voice = null;
        for (Voice v : voices) if (v.sound.equals(sound)) voice = v;
        if (voice == null) {
            voice = new Voice(sound);
            voices.add(voice);
        }
        voice.gain = (float) gain;
        voice.pitch = (float) Math.max(0.5, Math.min(2.0, pitch));
    }

    private static double approach(double value, double target, double step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }
}
