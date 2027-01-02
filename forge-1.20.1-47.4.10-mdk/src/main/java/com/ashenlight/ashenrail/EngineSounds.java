package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

// Plays the motor sound of every locomotive that has one (see TrainCar.hasEngineSound).
// EngineMix decides what is heard; this class keeps the matching loops playing. Client only.
// How loud they are is a setting: see ClientConfig.
//
// Under the motors there is the sound of a locomotive that is switched on (see Idle): the buzz
// of an electric one, the idling engine of a diesel.
//
// Which recordings a locomotive plays is its own business (TrainCar.getEngineSet).
//
// The track is separate: every train rolls and every car clacks over it, with a locomotive or without
// one (see RollingSound and TrainCar.playTrackClack).
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class EngineSounds {

    private EngineSounds() {}

    // The volume an engine's recordings play at for an Engine Volume setting (1 is the normal
    // setting, 2 the highest): evenly from silent at 0 to the engine's own volume at 1 (see
    // EngineSet), then evenly on to 1.0 at 2. 1.0 is the sound file at full volume, which is
    // the most the game can play.
    static float engineVolume(float normal, float setting) {
        return setting <= 1.0f ? normal * setting : normal + (1.0f - normal) * (setting - 1.0f);
    }

    // The sound of a locomotive that is switched on (see TrainCar.isPowered): which sound,
    // and how loud, is the locomotive's own business (TrainCar.getIdleSound). It is there
    // whatever the lever is doing - power, neutral or brake - and it comes up and dies away
    // over a second.
    private static final float IDLE_FADE = 1.0f / 20.0f;

    // the engine of each locomotive, by the locomotive's id
    private static final Map<Integer, Player> players = new HashMap<>();
    // the buzz of each locomotive, by the locomotive's id
    private static final Map<Integer, Idle> idles = new HashMap<>();
    private static ClientLevel trackedLevel = null;
    private static long tickCounter = 0;

    // runs after all entities have moved this tick
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            players.values().forEach(Player::stop);
            players.clear();
            idles.values().forEach(Idle::stop);
            idles.clear();
            trackedLevel = level;
        }
        if (level == null || mc.isPaused()) return;
        tickCounter++;

        float setting = ClientConfig.ENGINE_VOLUME.get() / 100.0f;

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.hasEngineSound() || !car.isAlive()) continue;

            EngineSet set = car.getEngineSet();
            Player player = players.computeIfAbsent(car.getId(), id -> new Player(set, car));
            player.lastSeenTick = tickCounter;
            player.tick(mc, car, engineVolume(set.volume(), setting));

            Idle idle = idles.computeIfAbsent(car.getId(), id -> new Idle());
            idle.lastSeenTick = tickCounter;
            // (player.level: how much of the engine is heard working, 0 to 1)
            idle.tick(mc, car, setting, player.level());
        }

        // locomotives that are gone (broken, unloaded)
        Iterator<Player> it = players.values().iterator();
        while (it.hasNext()) {
            Player player = it.next();
            if (player.lastSeenTick != tickCounter) {
                player.stop();
                it.remove();
            }
        }
        Iterator<Idle> idle = idles.values().iterator();
        while (idle.hasNext()) {
            Idle gone = idle.next();
            if (gone.lastSeenTick != tickCounter) {
                gone.stop();
                idle.remove();
            }
        }
    }

    // the engine of one locomotive
    private static final class Player {
        private final EngineMix mix;
        private final Map<String, LoopSound> playing = new HashMap<>();
        long lastSeenTick;

        Player(EngineSet set, TrainCar car) {
            this.mix = new EngineMix(set);
            this.mix.begin(car.getAbsSpeed(), car.getTopSpeed(), working(car));
        }

        // what its lever asks of the motors: to pull (1), to brake (-1), or nothing
        private static int working(TrainCar car) {
            return car.isPowered() ? Integer.signum(car.getLever()) : 0;
        }

        void tick(Minecraft mc, TrainCar car, float volume) {
            // a car's speed is how far it moved this tick, forwards or backwards. the motors
            // work while its lever is on power (above 0) or on the brake (below 0).
            // (a locomotive that is switched off is silent, even while its brakes are on)
            mix.tick(car.getAbsSpeed(), car.getTopSpeed(), TrainCar.TYPICAL_ACCELERATION, working(car));

            Vec3 at = car.position();
            Map<String, LoopSound> wanted = new HashMap<>();
            for (EngineMix.Voice voice : mix.voices()) {
                LoopSound sound = playing.remove(voice.sound);
                // Minecraft drops a sound when it has no free sound channel: start it again
                if (sound != null && sound.wasDropped(mc)) sound = null;
                if (sound == null) {
                    sound = new LoopSound(voice.sound, at);
                    sound.update(at, Math.min(1.0f, voice.gain * volume), voice.pitch);
                    mc.getSoundManager().play(sound);
                } else {
                    sound.update(at, Math.min(1.0f, voice.gain * volume), voice.pitch);
                }
                wanted.put(voice.sound, sound);
            }
            // what is left is no longer needed (it has been silent for a while)
            playing.values().forEach(LoopSound::finish);
            playing.clear();
            playing.putAll(wanted);
        }

        float level() {
            return (float) mix.level();
        }

        void stop() {
            playing.values().forEach(LoopSound::finish);
            playing.clear();
        }
    }

    // the sound of one locomotive that is switched on
    private static final class Idle {
        private LoopSound sound = null;
        // how far it has come up: 0 silent, 1 all there
        private float level = 0.0f;
        long lastSeenTick;

        // setting: the player's engine volume, 1 is normal. working: how much of the engine
        // is heard working, 0 to 1 - an idling engine drops back under it.
        void tick(Minecraft mc, TrainCar car, float setting, float working) {
            level = car.isPowered() ? Math.min(1.0f, level + IDLE_FADE) : Math.max(0.0f, level - IDLE_FADE);
            if (level <= 0.0f) {
                stop();
                return;
            }

            float under = 1.0f - (1.0f - car.getIdleUnderEngine()) * working;
            float volume = Math.min(1.0f, level * car.getIdleVolume() * under * setting);

            Vec3 at = car.position();
            // Minecraft drops a sound when it has no free sound channel: start it again
            if (sound != null && sound.wasDropped(mc)) sound = null;
            if (sound == null) {
                sound = new LoopSound(car.getIdleSound(), at);
                sound.update(at, volume, 1.0f);
                mc.getSoundManager().play(sound);
            } else {
                sound.update(at, volume, 1.0f);
            }
        }

        void stop() {
            if (sound != null) sound.finish();
            sound = null;
        }
    }

    // one sound file following a locomotive. its volume and pitch are set from outside every tick.
    private static final class LoopSound extends AbstractTickableSoundInstance {
        private static final float END_FADE = 0.06f;
        private final long startedTick = tickCounter;
        private boolean finishing = false;

        LoopSound(String name, Vec3 pos) {
            super(SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, name)),
                    SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.attenuation = Attenuation.LINEAR;
            this.volume = 0;
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
        }

        void update(Vec3 pos, float volume, float pitch) {
            this.x = pos.x;
            this.y = pos.y;
            this.z = pos.z;
            this.volume = volume;
            this.pitch = pitch;
        }

        // fades out quickly and ends
        void finish() {
            this.finishing = true;
        }

        boolean wasDropped(Minecraft mc) {
            return isStopped() || (tickCounter - startedTick > 2 && !mc.getSoundManager().isActive(this));
        }

        // loops start silent and are blended in
        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (!finishing) return;
            this.volume -= END_FADE;
            if (this.volume <= 0) {
                this.volume = 0;
                this.stop();
            }
        }
    }
}
