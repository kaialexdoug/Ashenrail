package com.ashenlight.ashenrail;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// What someone who sits in one car of a train sees of the next one.
//
// The box that the crosshair finds a car by cannot turn with the car. On a diagonal it is so much
// wider than the car that it reaches beside, or even around, whoever sits in the car in front: they
// would open a box car behind them while they look out to the side. So for them a car that can be
// clicked is only where they really see it. (The tender has this of its own, for its chute.)
public final class RiderSight {
    // how far someone can click from, in blocks, and a bit
    private static final double SIGHT = 8.0d;
    // how high the lowest part of a car is that counts
    private static final double BOTTOM = 0.3d;

    private RiderSight() {}

    // Whether the player of this game sits in a car that is coupled to this one, and does not look
    // at this one. (False on the server, which has no crosshair.)
    public static boolean looksPast(TrainCar car) {
        return car.level().isClientSide && (looksPast(car, car.getCoupledCar(true)) || looksPast(car, car.getCoupledCar(false)));
    }

    private static boolean looksPast(TrainCar car, TrainCar next) {
        if (next == null) return false;
        for (Entity rider : next.getPassengers()) {
            if (!(rider instanceof Player player) || !player.isLocalPlayer()) continue;

            double halfWidth = car.getCarWidth() / 2.0d, halfLength = car.getCarLength() / 2.0d;
            AABB body = new AABB(-halfWidth, BOTTOM, -halfLength, halfWidth, car.getCarHeight(), halfLength);
            Vec3 from = asSeenFrom(car, player.getEyePosition().subtract(car.position()));
            return body.clip(from, from.add(asSeenFrom(car, player.getLookAngle().scale(SIGHT)))).isEmpty();
        }
        return false;
    }

    // something measured from a car's position, in the car's own terms: across it, up, and toward
    // its nose
    private static Vec3 asSeenFrom(TrainCar car, Vec3 offset) {
        double yaw = Math.toRadians(car.getYRot());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new Vec3(offset.x * cos + offset.z * sin, offset.y, -offset.x * sin + offset.z * cos);
    }
}
