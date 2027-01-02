package com.ashenlight.ashenrail;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

// Cars are solid: nothing walks through one, and a moving one strikes what is in its way.
//
// The game's own way of making an entity solid goes by its bounding box, and that box cannot
// turn: on diagonal track and in curves it is far bigger than the car it is round (see
// TrainCar.makeBoundingBox), which would put walls of nothing beside every car that does not
// stand square to the world. So a car has a box of its own here, which turns with it - as
// long, as wide and as high as the car - and whatever gets into that box is moved straight
// back out of it, by the shortest way.
//
// Who does the moving goes by who moves the thing otherwise: the server for mobs, boats and
// the like (tick, below, which every car calls), and each player's own game for that player
// (ClientCarCollision).
public final class CarCollision {

    private CarCollision() {}

    // the box begins this far above the bottom of the track the car stands on, in blocks, so
    // that what is under a bridge is not in it
    private static final double FLOOR = 0.1d;
    // something that is moved out of a box is put this far clear of it
    private static final double CLEAR = 1.0e-3d;

    // ---- being struck by a moving car -------------------------------------------------------
    //
    // What the leading end of a moving car runs into is thrown ahead and off to the nearer
    // side, clear of the track - so that it is struck once, and not again and again as the
    // car catches up with it - and hurt: further and worse the faster the car came at it.
    // (Speeds are in blocks per tick: a train's top speed is 0.4.)

    // a moving car strikes what is this close in front of its leading end, in blocks
    private static final double STRIKE_AHEAD = 0.1d;

    // how fast it is thrown along the ground: this, and this much more for each block per
    // tick of the car's speed - always faster than the car, so that it is thrown clear
    public static final double KNOCK_LEAST = 0.05d;
    public static final double KNOCK_PER_SPEED = 2.0d;
    // how much of that is to the side, for each part that is straight ahead
    public static final double KNOCK_ASIDE = 0.8d;
    // how fast it is thrown upward, for each block per tick of the car's speed
    public static final double LIFT_PER_SPEED = 1.0d;

    // A car slower than this only shoves: it does no harm. Faster, and what it strikes loses
    // this many half hearts for each block per tick over that - 16 at top speed.
    public static final double HARMLESS_SPEED = 0.04d;
    public static final double DAMAGE_PER_SPEED = 45.0d;

    // ---- the box ----------------------------------------------------------------------------

    // the way a car's nose points, flat on the ground, and the way to its left
    public static Vec3 forward(TrainCar car) {
        double yaw = Math.toRadians(car.getYRot());
        return new Vec3(-Math.sin(yaw), 0.0d, Math.cos(yaw));
    }

    public static Vec3 left(Vec3 forward) {
        return new Vec3(forward.z, 0.0d, -forward.x);
    }

    // The way out of a car, for something that is in its box.
    //   move   - how far it has to be moved to be clear of the car
    //   depth  - the length of that, in blocks: how deep in the car it is
    //   end    - which way that is: 1 out past the car's nose, -1 out past its tail, 0 out of
    //            its side
    //   across - where the thing is: this far to the left of the middle of the car, in blocks
    //            (negative: to the right)
    public record Exit(Vec3 move, double depth, int end, double across) {}

    // The shortest way out of `car` for `entity`, or null if it is not in the car's box.
    //   cars    - the cars around, this one among them: an end of the car that another car
    //             stands at is no way out (see shut)
    //   leading - 1 if the car is moving nose first, -1 if tail first, 0 if it stands: a
    //             moving car's box reaches a little ahead of it
    public static Exit exit(TrainCar car, Entity entity, List<TrainCar> cars, int leading) {
        Vec3 forward = forward(car);
        Vec3 left = left(forward);
        double dx = entity.getX() - car.getX();
        double dz = entity.getZ() - car.getZ();
        double along = dx * forward.x + dz * forward.z;
        double across = dx * left.x + dz * left.z;

        double place = car.getY() + car.getRiseAt(along);
        if (entity.getY() >= place + car.getHeightNow() || entity.getY() + entity.getBbHeight() <= place + FLOOR) return null;

        // (the thing is taken to be as wide every way as its own box is)
        double reach = entity.getBbWidth() / 2.0d;
        double halfLength = car.getCarLength() / 2.0d + reach;
        double halfWidth = car.getWidthNow() / 2.0d + reach;

        double toNose = halfLength + (leading > 0 ? STRIKE_AHEAD : 0.0d) - along;
        double toTail = halfLength + (leading < 0 ? STRIKE_AHEAD : 0.0d) + along;
        double toLeft = halfWidth - across;
        double toRight = halfWidth + across;
        if (toNose <= 0.0d || toTail <= 0.0d || toLeft <= 0.0d || toRight <= 0.0d) return null;

        // out of the nearer side - unless an end is nearer still, and leads somewhere
        double least = Math.min(toLeft, toRight);
        int end = 0;
        if (toNose < least && !shut(car, cars, true, entity.getBbWidth())) {
            least = toNose;
            end = 1;
        }
        if (toTail < least && !shut(car, cars, false, entity.getBbWidth())) {
            least = toTail;
            end = -1;
        }

        Vec3 way = end != 0 ? forward.scale(end) : left.scale(toLeft <= toRight ? 1.0d : -1.0d);
        return new Exit(way.scale(least + CLEAR), least + CLEAR, end, across);
    }

    // Whether another car stands so close beyond one end of `car` that something this wide
    // cannot be between the two - as coupled cars do, for a player. Going out by that end
    // would only lead into the other car, which would send it straight back.
    private static boolean shut(TrainCar car, List<TrainCar> cars, boolean nose, double width) {
        Vec3 forward = forward(car);
        Vec3 left = left(forward);

        for (TrainCar other : cars) {
            if (other == car || other.isRemoved()) continue;

            double dx = other.getX() - car.getX();
            double dz = other.getZ() - car.getZ();
            double along = (dx * forward.x + dz * forward.z) * (nose ? 1.0d : -1.0d);
            double across = dx * left.x + dz * left.z;
            // (beyond the other end, or on another line)
            if (along <= 0.0d || Math.abs(across) > (car.getWidthNow() + other.getWidthNow()) / 2.0d) continue;

            double gap = along - (car.getCarLength() + other.getCarLength()) / 2.0d;
            if (gap < width) return true;
        }
        return false;
    }

    // How far something is from a car's box, in blocks: 0 if it is in it or touching it.
    public static double distance(TrainCar car, Entity entity) {
        Vec3 forward = forward(car);
        Vec3 left = left(forward);
        double dx = entity.getX() - car.getX();
        double dz = entity.getZ() - car.getZ();
        double reach = entity.getBbWidth() / 2.0d;

        double place = car.getY() + car.getRiseAt(dx * forward.x + dz * forward.z);
        double along = Math.max(0.0d, Math.abs(dx * forward.x + dz * forward.z) - car.getCarLength() / 2.0d - reach);
        double across = Math.max(0.0d, Math.abs(dx * left.x + dz * left.z) - car.getWidthNow() / 2.0d - reach);
        double below = place - (entity.getY() + entity.getBbHeight());
        double above = entity.getY() - (place + car.getHeightNow());
        double upright = Math.max(0.0d, Math.max(below, above));

        return Math.sqrt(along * along + across * across + upright * upright);
    }

    // ---- moving things out of it ------------------------------------------------------------

    // the cars that matter to something in a car: the car itself, and the ones next to it
    private static final double CARS_AROUND = 6.0d;
    // something wedged between two cars is not moved to and fro between them for ever
    private static final int ROUNDS = 3;

    // Moves something as far as the blocks around it allow, and takes away whatever of its
    // own speed was carrying it the other way: it does not go on walking into the car.
    private static void push(Entity entity, Vec3 by) {
        Vec3 allowed = Entity.collideBoundingBox(entity, by, entity.getBoundingBox(), entity.level(), List.of());
        entity.setPos(entity.getX() + allowed.x, entity.getY() + allowed.y, entity.getZ() + allowed.z);

        Vec3 out = by.normalize();
        Vec3 speed = entity.getDeltaMovement();
        double into = speed.dot(out);
        if (into < 0.0d) entity.setDeltaMovement(speed.subtract(out.scale(into)));
    }

    // Whether `mover` is in a car - and, if `move` is set, moves it out of every car it is
    // in. Works on both sides: this is what a player's own game does for that player.
    public static boolean keepOut(Entity mover, boolean move) {
        Level level = mover.level();
        boolean wasIn = false;

        for (int round = 0; round < ROUNDS; round++) {
            List<TrainCar> cars = level.getEntitiesOfClass(TrainCar.class, mover.getBoundingBox().inflate(CARS_AROUND));
            boolean in = false;

            for (TrainCar car : cars) {
                Exit exit = exit(car, mover, cars, 0);
                if (exit == null) continue;

                in = true;
                if (move) push(mover, exit.move());
            }

            if (!in) break;
            wasIn = true;
            if (!move) break;
        }
        return wasIn;
    }

    // what a car is solid to: whatever can be pushed about at all (mobs, players, boats and
    // minecarts - not things lying on the ground, and not what is riding something)
    private static boolean meets(Entity entity) {
        return entity.isPushable() && !entity.isPassenger() && !(entity instanceof TrainCar) && !entity.noPhysics;
    }

    // a player, or what a player is steering, is moved by that player's own game
    private static boolean movedByAPlayer(Entity entity) {
        return entity instanceof Player || entity.getControllingPassenger() instanceof Player;
    }

    // Server: called by every car, every tick, once it has taken its step. Moves what is in
    // the car out of it, and strikes what the car has run into.
    public static void tick(TrainCar car) {
        Level level = car.level();
        AABB around = car.getBoundingBox().inflate(1.0d);
        List<Entity> near = level.getEntities(car, around, CarCollision::meets);
        if (near.isEmpty()) return;

        List<TrainCar> cars = level.getEntitiesOfClass(TrainCar.class, around.inflate(CARS_AROUND));

        // which way the car went this tick, and how far
        Vec3 forward = forward(car);
        double step = (car.getX() - car.xo) * forward.x + (car.getZ() - car.zo) * forward.z;
        int leading = Math.abs(step) < 1.0e-4d ? 0 : (step > 0.0d ? 1 : -1);

        for (Entity entity : near) {
            Exit exit = exit(car, entity, cars, leading);
            if (exit == null) continue;

            if (!movedByAPlayer(entity)) push(entity, exit.move());

            // The car ran into it if its way out is by the end the car is moving toward, and
            // it is no deeper in the car than the car has just come: a step, and one more
            // for a player, whose own game is a moment behind. (What is deeper in was in the
            // car already - someone who has just got off it, say.)
            double speed = Math.abs(step);
            if (leading != 0 && exit.end() == leading && exit.depth() <= STRIKE_AHEAD + 2.0d * speed + 2.0d * CLEAR) {
                strike(car, entity, forward.scale(leading), speed, exit.across());
            }
        }
    }

    // `travel`: the way the car is going. `speed`: how fast, in blocks per tick.
    private static void strike(TrainCar car, Entity entity, Vec3 travel, double speed, double across) {
        // how fast the car comes at it: what is already going the same way is struck less
        // hard, and what is going faster than the car - thrown by it a moment ago - not at
        // all. (The server does not know how fast a player is moving.)
        double own = entity instanceof Player ? 0.0d : entity.getDeltaMovement().dot(travel);
        double impact = speed - Math.max(0.0d, own);
        if (impact <= 0.0d) return;

        double held = 0.0d;
        if (entity instanceof LivingEntity living) {
            if (impact > HARMLESS_SPEED) {
                living.hurt(TrainCrash.source(car.level(), TrainCrash.RUN_OVER, car), (float) ((impact - HARMLESS_SPEED) * DAMAGE_PER_SPEED));
            }
            held = living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        }
        if (held >= 1.0d) return;

        // ahead, and off to the side of the track it is nearer to
        Vec3 aside = left(forward(car)).scale((across >= 0.0d ? 1.0d : -1.0d) * KNOCK_ASIDE);
        Vec3 away = travel.add(aside).normalize();

        double push = (KNOCK_LEAST + impact * KNOCK_PER_SPEED) * (1.0d - held);
        double lift = impact * LIFT_PER_SPEED * (1.0d - held);

        entity.setDeltaMovement(away.x * push, Math.max(entity.getDeltaMovement().y, lift), away.z * push);
        entity.hasImpulse = true;
        // (a player's own game is told)
        entity.hurtMarked = true;
    }
}
