package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// The sparks at the wheels of every car. Client only.
//
// Wheels throw sparks in two cases: in a tight curve, and while the brakes of the car's train
// are on as hard as they go. There are more of them the faster the car is going, and in a
// curve, the tighter the curve is. How tight a curve has to be and how many sparks there are
// are settings: see ClientConfig.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class WheelSparks {

    private WheelSparks() {}

    // how many sparks one car throws in a tick when it throws the most (at the normal setting)
    private static final double MOST_SPARKS = 3.0d;
    // cars slower than this throw none, and cars this fast or faster throw the most
    // (blocks per tick)
    private static final double SLOWEST = 0.04d;
    private static final double FASTEST = TrainCar.BRISK_SPEED * 0.6d;
    // even a slow car throws this share of them
    private static final double SLOW_SHARE = 0.25d;
    // a curve that is only just tight enough gives this share, and one of half that radius all of them
    private static final double GENTLE_SHARE = 0.15d;

    // where a wheel meets the rail: this far to the side of the middle of the track, and this
    // high above the bottom of the track block, in blocks
    private static final double WHEEL_SIDE = 6.5d / 16.0d;
    private static final double RAIL_TOP = 3.0d / 16.0d;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused()) return;

        double sparkRadius = ClientConfig.SPARK_RADIUS.get();
        double amount = ClientConfig.SPARK_AMOUNT.get() / 100.0d;
        if (amount <= 0.0d) return;

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof TrainCar car) || !car.isAlive()) continue;

            double[] axles = car.getAxleOffsets();
            double speed = car.getAbsSpeed();
            if (axles.length == 0 || speed < SLOWEST) continue;

            // 0 on straight track, up to 1 in the tightest curves
            double trackRadius = car.getTrackRadius();
            double curve = trackRadius < sparkRadius
                    ? Mth.clamp((sparkRadius - trackRadius) / (sparkRadius * 0.5d), GENTLE_SHARE, 1.0d)
                    : 0.0d;
            double brake = car.isBrakingHard() ? 1.0d : 0.0d;

            double fast = Mth.clamp((speed - SLOWEST) / (FASTEST - SLOWEST), 0.0d, 1.0d);
            double sparks = Math.max(curve, brake) * (SLOW_SHARE + (1.0d - SLOW_SHARE) * fast) * MOST_SPARKS * amount;

            // the part after the point is the chance of one more
            int count = (int) sparks;
            if (level.random.nextDouble() < sparks - count) count++;

            for (int i = 0; i < count; i++) {
                throwSpark(level, car, axles, speed);
            }
        }
    }

    // one spark, from under a wheel picked at random
    private static void throwSpark(ClientLevel level, TrainCar car, double[] axles, double speed) {
        RandomSource random = level.random;

        double yaw = Math.toRadians(car.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0d, Math.cos(yaw));
        Vec3 sideways = new Vec3(-forward.z, 0.0d, forward.x);

        double axle = axles[random.nextInt(axles.length)] + (random.nextDouble() - 0.5d) * 0.1d;
        double side = random.nextBoolean() ? 1.0d : -1.0d;
        Vec3 at = car.position()
                .add(forward.scale(axle))
                .add(sideways.scale(side * WHEEL_SIDE))
                .add(0.0d, RAIL_TOP + 0.02d, 0.0d);

        // It flies along with the car, but slower, so it is left behind; and a little out to
        // the side and upward. (A car's speed is negative while it is backing up.)
        double travel = Math.signum(car.speed);
        Vec3 velocity = forward.scale(travel * speed * (0.15d + 0.5d * random.nextDouble()))
                .add(sideways.scale(side * (0.01d + 0.05d * random.nextDouble())))
                .add(0.0d, 0.03d + 0.09d * random.nextDouble(), 0.0d);

        level.addParticle(AshenRail.WHEEL_SPARK.get(), at.x, at.y, at.z, velocity.x, velocity.y, velocity.z);
    }
}
