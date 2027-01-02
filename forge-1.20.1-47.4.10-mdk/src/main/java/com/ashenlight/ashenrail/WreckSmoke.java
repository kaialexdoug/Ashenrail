package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// The smoke of a derailed car. Client only.
//
// A car that has come off the track goes on smoking for as long as it stands there: a puff
// now and then, from anywhere in it - end to end, side to side, floor to roof. (The burst of
// smoke at the moment of the crash is the server's: see TrainCrash.)
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class WreckSmoke {

    private WreckSmoke() {}

    // how many puffs a car gives off in a tick, on average
    private static final double PUFFS_PER_TICK = 0.9d;
    // one puff in this many is a big dark one; the rest are thin
    private static final int BIG_ONE_IN = 2;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;

        RandomSource random = level.random;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive() || !car.isDerailed()) continue;
            if (random.nextDouble() >= PUFFS_PER_TICK) continue;

            Vec3 forward = CarCollision.forward(car);
            Vec3 left = CarCollision.left(forward);
            double along = (random.nextDouble() - 0.5d) * car.getCarLength();
            double across = (random.nextDouble() - 0.5d) * car.getWidthNow();
            double up = 0.3d + random.nextDouble() * (car.getHeightNow() - 0.3d);

            level.addParticle(random.nextInt(BIG_ONE_IN) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    car.getX() + forward.x * along + left.x * across,
                    car.getY() + up,
                    car.getZ() + forward.z * along + left.z * across,
                    0.0d, 0.02d, 0.0d);
        }
    }
}
