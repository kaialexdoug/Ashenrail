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
import java.util.Map;

// The wheels of a car rolling over the track, heard for as long as it rolls. Client only.
//
// The clacks over the joints in the rails come on top of this: see TrainCar.playTrackClack.
//
// There are four recordings of it (track_roll_1 to 4), and each car plays one of them over and over:
// the one that the fewest others are playing. The cars of a train all begin to roll at once, and
// would make the very same noise if they played the same one.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class RollingSound extends AbstractTickableSoundInstance {
    private static final int RECORDINGS = 4;

    // from how far away it begins, in blocks: a little further than a sound is heard
    private static final double RANGE = 20.0d;
    // how much louder or softer it gets in a tick, at most
    private static final float FADE = 0.05f;

    // what is playing, by the car's id
    private static final Map<Integer, RollingSound> playing = new HashMap<>();
    private static ClientLevel trackedLevel = null;

    private final TrainCar car;
    private final int recording;
    private int age = 0;

    private RollingSound(TrainCar car, int recording) {
        super(SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_roll_" + recording)),
                SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.recording = recording;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0f;
        this.follow();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != trackedLevel) {
            playing.clear();   // (the game stops every sound itself when a world is left)
            trackedLevel = mc.level;
        }
        if (mc.level == null || mc.isPaused()) return;

        // (one that Minecraft dropped, because it had no free sound channel, is started again)
        playing.values().removeIf(sound -> sound.isStopped() || (++sound.age > 2 && !mc.getSoundManager().isActive(sound)));

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive() || car.getRollingVolume() <= 0.0f) continue;
            if (playing.containsKey(car.getId()) || !inEarshot(mc, car)) continue;

            RollingSound sound = new RollingSound(car, leastPlayed());
            playing.put(car.getId(), sound);
            mc.getSoundManager().play(sound);
        }
    }

    private static int leastPlayed() {
        int[] players = new int[RECORDINGS + 1];
        for (RollingSound sound : playing.values()) players[sound.recording]++;

        int least = 1;
        for (int recording = 2; recording <= RECORDINGS; recording++) {
            if (players[recording] < players[least]) least = recording;
        }
        return least;
    }

    // (a long train would take up many of the sounds the game can play at a time)
    private static boolean inEarshot(Minecraft mc, TrainCar car) {
        return mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(car.position()) < RANGE * RANGE;
    }

    private void follow() {
        this.x = this.car.getX();
        this.y = this.car.getY();
        this.z = this.car.getZ();
    }

    // it starts silent and fades in
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        this.follow();

        float wanted = this.car.isAlive() && inEarshot(Minecraft.getInstance(), this.car) ? this.car.getRollingVolume() : 0.0f;
        if (this.volume < wanted) this.volume = Math.min(wanted, this.volume + FADE);
        else this.volume = Math.max(wanted, this.volume - FADE);

        if (wanted <= 0.0f && this.volume <= 0.0f) this.stop();
    }
}
