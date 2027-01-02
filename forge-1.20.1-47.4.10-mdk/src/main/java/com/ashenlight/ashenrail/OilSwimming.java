package com.ashenlight.ashenrail;

import com.google.common.collect.MapMaker;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

// What is heard of someone who moves through oil: a plop when they get into it, and then a slimy stroke
// every so far, whichever way they move. (The game has such sounds for water alone.)
//
// Players are followed twice, as the game does it with their steps: they hear themselves at once on
// their own client, and the server tells everybody else. Animals are followed by the server only.
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public final class OilSwimming {
    // How far apart the strokes are, in blocks, and in ticks at the least.
    private static final double STROKE = 1.3d;
    private static final int APART = 9;
    // Whoever moves less than this in a tick rests. When they set off again so much of a stroke is
    // behind them already, so that they are heard soon.
    private static final double RESTING = 0.01d, BEGUN = 0.9d;
    // further than anyone swims in a tick: they were put somewhere else
    private static final double TOO_FAR = 3.0d;
    // ticks after it came into the world in which something that is in oil has not just got into it
    private static final int JUST_LOADED = 5;
    // Ticks out of it after which getting in again makes a plop. (Who keeps swimming upward at the surface
    // hops out of it for a moment again and again.)
    private static final int OUT = 10;

    private static final class Swimmer {
        private Vec3 place;
        private double moved = BEGUN;
        private int quiet = 0, out = 0;

        private Swimmer(Vec3 place) {
            this.place = place;
        }
    }

    // everything that is in oil, or was a moment ago. (By the object itself, as client and server both have one of a player.)
    private static final Map<LivingEntity, Swimmer> SWIMMERS = new MapMaker().weakKeys().makeMap();

    private OilSwimming() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide && !(entity instanceof Player player && player.isLocalPlayer())) return;

        Swimmer swimmer = SWIMMERS.isEmpty() ? null : SWIMMERS.get(entity);
        if (!entity.isInFluidType(AshenRail.OIL_TYPE.get()) || entity.isPassenger() || entity.isSpectator() || !entity.isAlive()) {
            if (swimmer == null) return;
            // (what they move outside is no swimming)
            swimmer.place = entity.position();
            if (++swimmer.out > OUT) SWIMMERS.remove(entity);
            return;
        }
        if (swimmer == null) {
            SWIMMERS.put(entity, new Swimmer(entity.position()));
            if (entity.tickCount > JUST_LOADED) play(entity, AshenRail.OIL_SPLASH_SOUND.get(), 0.15d + 0.6d * entity.getDeltaMovement().length(), 0.7d);
            return;
        }

        double step = entity.position().distanceTo(swimmer.place);
        swimmer.place = entity.position();
        swimmer.quiet++;
        swimmer.out = 0;
        if (step < RESTING || step > TOO_FAR) {
            swimmer.moved = Math.max(swimmer.moved, BEGUN);
            return;
        }

        swimmer.moved += step;
        if (swimmer.moved < STROKE || swimmer.quiet < APART) return;
        swimmer.moved = 0.0d;
        swimmer.quiet = 0;
        // (the faster, the louder)
        play(entity, AshenRail.OIL_SWIM_SOUND.get(), 0.12d + 1.2d * step, 0.45d);
    }

    private static void play(LivingEntity entity, SoundEvent sound, double volume, double loudest) {
        entity.playSound(sound, (float) Math.min(volume, loudest), Mth.lerp(entity.getRandom().nextFloat(), 0.9f, 1.1f));
    }
}
