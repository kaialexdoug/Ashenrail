package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

// Plays the horn of every locomotive whose horn is on (see TrainCar.isHornOn). Client only.
//
// A horn is one short sound that repeats without a seam for as long as the horn is held. It
// does not start or stop all at once: it swells up from silence in a fifth of a second, and
// dies away when the key is let go. A steam whistle also rises to its note as it swells and
// sinks back as it dies away; an electric horn stays on its note (see TrainCar.getHornFlat).
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class HornSounds {

    private HornSounds() {}

    // how much of the sound file's own loudness a horn has (1 is the most the game can play)
    private static final float VOLUME = 1.0f;
    // how much the horn swells each tick while it is held, and sinks each tick once let go
    private static final float SWELL = 0.25f;
    private static final float SINK = 0.16f;

    // the horn that is playing for each locomotive, by the locomotive's id
    private static final Map<Integer, Horn> horns = new HashMap<>();
    private static ClientLevel trackedLevel = null;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            horns.values().forEach(Horn::cut);
            horns.clear();
            trackedLevel = level;
        }
        if (level == null || mc.isPaused()) return;

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive() || !car.isHornOn()) continue;
            SoundEvent sound = car.getHornSound();
            if (sound == null) continue;

            // (Minecraft drops a sound when it has no free sound channel: it is started again)
            Horn horn = horns.get(car.getId());
            if (horn == null || horn.isOver(mc)) {
                horn = new Horn(car, sound);
                horns.put(car.getId(), horn);
                mc.getSoundManager().play(horn);
            }
        }

        horns.values().removeIf(horn -> horn.isOver(mc));
    }

    // the horn of one locomotive: it follows the locomotive, and looks at it every tick to see
    // whether the horn is still held
    private static final class Horn extends AbstractTickableSoundInstance {
        private final TrainCar car;
        // how far under its note it starts and ends (0: it stays on its note)
        private final float flat;
        // how far it has swelled: 0 silent, 1 full
        private float level = 0.0f;
        private int age = 0;

        Horn(TrainCar car, SoundEvent sound) {
            super(sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.car = car;
            this.flat = car.getHornFlat();
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.attenuation = Attenuation.LINEAR;
            this.volume = 0.0f;
            this.pitch = 1.0f - this.flat;
            this.x = car.getX();
            this.y = car.getY();
            this.z = car.getZ();
        }

        @Override
        public void tick() {
            this.age++;
            boolean held = this.car.isAlive() && this.car.isHornOn();
            this.level = held ? Math.min(1.0f, this.level + SWELL) : this.level - SINK;
            if (this.level <= 0.0f) {
                this.volume = 0.0f;
                this.stop();
                return;
            }

            this.x = this.car.getX();
            this.y = this.car.getY();
            this.z = this.car.getZ();
            this.volume = VOLUME * this.level;
            this.pitch = 1.0f - this.flat * (1.0f - this.level) * (1.0f - this.level);
        }

        // it starts silent and swells
        @Override
        public boolean canStartSilent() {
            return true;
        }

        void cut() {
            this.stop();
        }

        boolean isOver(Minecraft mc) {
            return this.isStopped() || (this.age > 2 && !mc.getSoundManager().isActive(this));
        }
    }
}
