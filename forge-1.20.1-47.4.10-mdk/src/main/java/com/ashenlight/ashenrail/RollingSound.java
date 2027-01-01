package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// The wheels of a train rolling over the track, heard for as long as it rolls. Client only.
//
// A train has one of these, however many cars it has, so a long one is no louder than a single car.
// It is heard from the part of the train that is nearest to the listener, and is louder the faster
// the train goes.
//
// The clacks over the joints in the rails come on top of this: see TrainCar.playTrackClack.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class RollingSound extends AbstractTickableSoundInstance {
    private static final SoundEvent ROLL = SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "track_roll"));

    // the speed it is at its loudest at, in blocks per tick: that of the fastest locomotive. It gets
    // evenly softer below that.
    private static final double LOUDEST_AT = 60.0d * TrainCar.KMH;
    // from how far away it begins, in blocks: a little further than a sound is heard
    private static final double RANGE = 20.0d;
    // how much louder or softer it gets in a tick, at most
    private static final float FADE = 0.05f;

    private static final List<RollingSound> playing = new ArrayList<>();
    private static ClientLevel trackedLevel = null;

    // the car that is nearest to the listener, and the train it is in: none once the sound is to end
    private TrainCar car;
    private List<TrainCar> train;
    private int age = 0;

    private RollingSound(List<TrainCar> train) {
        super(ROLL, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.train = train;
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
        playing.removeIf(sound -> sound.isStopped() || (++sound.age > 2 && !mc.getSoundManager().isActive(sound)));

        // Every train keeps the sound that one of its cars had. Where two trains have become one, or a
        // car is gone, a sound is left over: it fades away.
        List<RollingSound> left = new ArrayList<>(playing);
        Set<Entity> seen = new HashSet<>();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive() || seen.contains(car)) continue;
            List<TrainCar> train = trainOf(car);
            seen.addAll(train);
            if (loudness(car) <= 0.0f) continue;

            RollingSound sound = null;
            for (RollingSound one : left) {
                if (sound == null && train.contains(one.car)) sound = one;
            }
            if (sound != null) {
                left.remove(sound);
                sound.train = train;
                continue;
            }

            sound = new RollingSound(train);
            if (!sound.inEarshot()) continue;
            playing.add(sound);
            mc.getSoundManager().play(sound);
        }
        for (RollingSound sound : left) sound.train = List.of();
    }

    // A car's clacks over a joint in the rails (see TrainCar.playTrackClack). They go along with the car:
    // whoever rides in the train would leave them behind otherwise, and not hear the last of them.
    static void clack(TrainCar car, SoundEvent clacks, float volume) {
        Minecraft.getInstance().getSoundManager().play(
                new EntityBoundSoundInstance(clacks, SoundSource.NEUTRAL, volume, 1.0f, car, car.level().getRandom().nextLong()));
    }

    // the cars that are coupled together with this one, as far as they are in sight
    private static List<TrainCar> trainOf(TrainCar car) {
        List<TrainCar> train = new ArrayList<>(List.of(car));
        for (int i = 0; i < train.size(); i++) {
            for (boolean front : new boolean[] {true, false}) {
                TrainCar next = train.get(i).getCoupledCar(front);
                if (next != null && !train.contains(next)) train.add(next);
            }
        }
        return train;
    }

    // 0 to 1. A car that is off the track does not roll.
    private static float loudness(TrainCar car) {
        return car.isLoose() ? 0.0f : (float) Math.min(1.0d, car.getAbsSpeed() / LOUDEST_AT);
    }

    private static Vec3 listener() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    // goes to the point of the train that is nearest to the listener
    private void follow() {
        Vec3 listener = listener();
        double nearest = Double.POSITIVE_INFINITY;
        for (TrainCar one : this.train) {
            Vec3 along = TrainCar.forwardFromYaw(one.getYRot());
            double half = one.getCarLength() / 2.0d;
            Vec3 point = one.position().add(along.scale(Mth.clamp(listener.subtract(one.position()).dot(along), -half, half)));

            double distance = point.distanceToSqr(listener);
            if (distance >= nearest) continue;
            nearest = distance;
            this.car = one;
            this.x = point.x;
            this.y = point.y;
            this.z = point.z;
        }
    }

    private boolean inEarshot() {
        return listener().distanceToSqr(this.x, this.y, this.z) < RANGE * RANGE;
    }

    // it starts silent and fades in
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        this.follow();

        float wanted = !this.train.isEmpty() && this.car.isAlive() && this.inEarshot() ? loudness(this.car) : 0.0f;
        if (this.volume < wanted) this.volume = Math.min(wanted, this.volume + FADE);
        else this.volume = Math.max(wanted, this.volume - FADE);

        if (wanted <= 0.0f && this.volume <= 0.0f) this.stop();
    }
}
