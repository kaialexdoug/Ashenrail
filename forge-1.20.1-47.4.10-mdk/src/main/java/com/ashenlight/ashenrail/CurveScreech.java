package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

// The screech of wheels in a tight curve, for every car. Client only.
//
// There are two of them, as in the Train Sounds mod: a dull screech in curves that are
// somewhat tight, and a sharp, high one that joins in when the curve is very tight. Both work
// the same way, each with a radius of its own from the settings (see ClientConfig):
//
//   - The setting is the radius the screech begins at for a car going at a brisk speed
//     (TrainCar.BRISK_SPEED) or faster. A slower
//     car needs a tighter curve, so going faster brings the screech on in gentler curves.
//   - From there it gets louder the tighter the curve is and the faster the car goes.
//
// The sharp one is also heard, on any track, while the brakes of the car's train are on as
// hard as they go.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class CurveScreech {

    private CurveScreech() {}

    // How loud each screech gets at the normal setting (1 is the most the game can play), and
    // how much it changes per tick while dying away. It comes on twice as fast as that: a
    // tight curve is over in a second or two.
    //
    // They have to be heard over the motors, which play at half loudness. The curve recording
    // starts at once and is steady all the way through, so that it loops without a gap (the
    // one it was made from took a second to get going, by which time the curve was over).
    //
    // The sharp recording is the quieter of the two, so it plays as loud as the game can.
    private static final float DULL_VOLUME = 0.8f;
    private static final float DULL_FADE = 0.08f;
    private static final float SHARP_VOLUME = 1.0f;
    private static final float SHARP_FADE = 0.1f;

    // how much of its full loudness the sharp screech has while braking as hard as the brakes go
    private static final float BRAKE_SHARE = 0.6f;

    // A slow car needs a tighter curve to screech than a fast one. The radius it begins at
    // goes from this share of the setting, for a car that is barely moving, up to the whole
    // of it at a brisk speed.
    private static final double SLOW_SHARE = 0.4d;

    // A screech is at its loudest in a curve this many times tighter than the one it begins
    // on (at the speed the car is going).
    private static final double LOUDEST_AT = 2.5d;

    private static final String DULL_SOUND = "train_screech";
    private static final String SHARP_SOUND = "screech_suigun_1";

    // the two screeches of one car (either may be null while it is not playing)
    private static final class Pair {
        Screech dull;
        Screech sharp;
        long lastSeenTick;
    }

    private static final Map<Integer, Pair> cars = new HashMap<>();
    private static ClientLevel trackedLevel = null;
    private static long tickCounter = 0;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            cars.values().forEach(CurveScreech::silence);
            cars.clear();
            trackedLevel = level;
        }
        if (level == null || mc.isPaused()) return;
        tickCounter++;

        double dullRadius = ClientConfig.DULL_RADIUS.get();
        double sharpRadius = ClientConfig.SHARP_RADIUS.get();
        // the setting is in blocks per second, a car's speed in blocks per tick
        double minSpeed = ClientConfig.SCREECH_MIN_SPEED.get() / 20.0d;
        float volume = ClientConfig.SCREECH_VOLUME.get() / 100.0f;

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive()) continue;

            // how much of its full loudness each screech has, 0 to 1
            float dull = 0.0f, sharp = 0.0f;
            double speed = car.getAbsSpeed();
            if (speed > minSpeed && volume > 0.0f) {
                double radius = car.getTrackRadius();
                dull = loudness(radius, speed, dullRadius);
                sharp = loudness(radius, speed, sharpRadius);
                if (car.isBrakingHard()) sharp = Math.max(sharp, BRAKE_SHARE);
            }

            Pair pair = cars.get(car.getId());
            if (pair == null) {
                if (dull <= 0.0f && sharp <= 0.0f) continue;
                pair = new Pair();
                cars.put(car.getId(), pair);
            }
            pair.lastSeenTick = tickCounter;

            pair.dull = update(mc, car, pair.dull, DULL_SOUND, Math.min(1.0f, DULL_VOLUME * volume * dull), DULL_FADE);
            pair.sharp = update(mc, car, pair.sharp, SHARP_SOUND, Math.min(1.0f, SHARP_VOLUME * volume * sharp), SHARP_FADE);
        }

        // cars that are gone (broken, unloaded), and ones that have gone quiet
        Iterator<Pair> it = cars.values().iterator();
        while (it.hasNext()) {
            Pair pair = it.next();
            if (pair.lastSeenTick != tickCounter) {
                silence(pair);
                it.remove();
            } else if (pair.dull == null && pair.sharp == null) {
                it.remove();
            }
        }
    }

    // How much of its full loudness (0 to 1) a screech has for a car going at `speed` blocks
    // per tick round a curve of `radius` blocks. `fastRadius` is the screech's setting: the
    // radius it begins at for a car going at a brisk speed or faster.
    static float loudness(double radius, double speed, double fastRadius) {
        if (fastRadius <= 0.0d || Double.isInfinite(radius)) return 0.0f;

        // the radius it begins at for this car: the faster, the gentler the curve may be
        double brisk = Math.min(1.0d, speed / TrainCar.BRISK_SPEED);
        double begins = fastRadius * (SLOW_SHARE + (1.0d - SLOW_SHARE) * brisk);

        // how many times tighter than that the curve is
        double strain = begins / radius;
        if (strain <= 1.0d) return 0.0f;

        // (the square root makes it clearly heard soon after it begins, without a jump)
        return (float) Math.sqrt(Math.min(1.0d, (strain - 1.0d) / (LOUDEST_AT - 1.0d)));
    }

    // keeps one screech of one car going at `volume` (0: not wanted, it fades away). returns
    // the sound that is playing afterwards, or null.
    private static Screech update(Minecraft mc, TrainCar car, Screech sound, String name, float volume, float fade) {
        // gone quiet, or dropped by Minecraft because it had no free sound channel
        if (sound != null && (sound.isStopped() || sound.wasDropped(mc))) sound = null;

        if (sound == null) {
            if (volume <= 0.0f) return null;
            sound = new Screech(car, name);
            mc.getSoundManager().play(sound);
        }
        sound.target = volume;
        sound.fade = fade;
        return sound;
    }

    private static void silence(Pair pair) {
        if (pair.dull != null) pair.dull.target = 0.0f;
        if (pair.sharp != null) pair.sharp.target = 0.0f;
    }

    // one screech following one car, fading toward the loudness it has been told to have
    private static final class Screech extends AbstractTickableSoundInstance {
        private final TrainCar car;
        private final long startedTick = tickCounter;
        float target = 0.0f;
        float fade = 0.05f;

        Screech(TrainCar car, String name) {
            super(SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, name)),
                    SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.car = car;
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.attenuation = Attenuation.LINEAR;
            this.volume = 0.0f;
            this.x = car.getX();
            this.y = car.getY();
            this.z = car.getZ();
        }

        boolean wasDropped(Minecraft mc) {
            return tickCounter - startedTick > 2 && !mc.getSoundManager().isActive(this);
        }

        // it starts silent and fades in
        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (!car.isAlive()) target = 0.0f;

            if (volume < target) volume = Math.min(target, volume + fade * 2.0f);
            else if (volume > target) volume = Math.max(target, volume - fade);

            x = car.getX();
            y = car.getY();
            z = car.getZ();

            if (target <= 0.0f && volume <= 0.0f) stop();
        }
    }
}
