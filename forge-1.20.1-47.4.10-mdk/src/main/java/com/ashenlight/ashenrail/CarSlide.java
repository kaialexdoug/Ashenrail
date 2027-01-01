package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

// How a car goes on once it has run off the end of the track. Server only.
//
// It does not stop there: it goes straight on as fast as it was going, and comes to rest over the
// ground. It falls where there is no ground under any of it, climbs what is no higher than a slab,
// and stops against what is higher. What it slides into that is a car takes up half of its speed -
// and comes off the track, if it stood on one and was struck too hard for couplers.
//
// (A car that derails in a collision stays where the two met: see TrainCrash. But it can be
// shoved off its place by one of these.)
public final class CarSlide {
    // what is left of its speed each tick over the ground, and how much it loses besides, in
    // blocks per tick. From 60 km/h it slides for about 18 blocks, from 30 km/h for about 7.
    public static final double GRIP = 0.96d;
    public static final double DRAG = 0.002d;
    private static final double GRIP_IN_LIQUID = 0.85d;
    private static final double GRIP_IN_AIR = 0.99d;
    // slower than this, in blocks per tick, it stands
    private static final double STANDS = 0.01d;

    // how much faster it falls each tick (as a minecart does), and how fast at most
    private static final double GRAVITY = 0.04d;
    private static final double FASTEST_FALL = 3.0d;
    private static final double FASTEST_FALL_IN_LIQUID = 0.12d;
    // falling further than this, in blocks, it is heard to land
    private static final double HEARD_FALL = 1.0d;

    // A car's wheels run on top of the rails, this far above its own place, which is where the track
    // lies. Off the track they are what it stands on: its place is then this far under the ground.
    private static final double WHEELS = 3.0d / 16.0d;
    // the track as something to slide over: as high as its rails
    private static final VoxelShape TRACK = Block.box(0.0d, 0.0d, 0.0d, 16.0d, 3.0d, 16.0d);

    // what it climbs without stopping, in blocks
    private static final double CLIMBS = 0.6d;
    private static final double CLIMBS_BY = 1.0d / 16.0d;

    // Its path is looked at this many blocks at a time, and for blocks in the way it is taken to
    // be this far to each side of its middle: no more than the track it came from, so that a
    // platform or a wall beside the line does not hold it.
    private static final double PIECE = 0.1d;
    private static final double HALF_PATH = 0.35d;

    // two wrecks stop this far apart, in blocks: closer than couplers would
    private static final double WRECK_GAP = 0.1d;

    // a car that stands still looks this often, in ticks, whether the ground is still under it
    private static final int LOOK_EVERY = 10;

    private final TrainCar car;
    // along the ground, in blocks per tick
    private Vec3 speed;
    // downward, in blocks per tick, and how far it has fallen so far
    private double fall = 0.0d;
    private double fallen = 0.0d;

    public CarSlide(TrainCar car, Vec3 speed) {
        this.car = car;
        this.speed = speed;
    }

    public Vec3 speed() {
        return this.speed;
    }

    // something has run into it
    public void shove(Vec3 by) {
        this.speed = this.speed.add(by);
    }

    // ---- one tick ------------------------------------------------------------------------------

    public void tick() {
        // (it took its step for this tick when it came off the track)
        if (this.car.hasMovedThisTick()) return;
        if (this.speed.lengthSqr() == 0.0d && this.fall == 0.0d && (this.car.tickCount + this.car.getId()) % LOOK_EVERY != 0) return;

        this.slide(1.0d);
        this.drop();
        this.slowDown();
    }

    // moves it on along the ground by this much of a tick's step
    public void slide(double share) {
        this.car.markMoved();
        double wanted = this.speed.length() * share;
        if (wanted < 1.0e-6d) return;
        Vec3 way = this.speed.normalize();

        // the car that is nearest in its way, and how far it is to that one
        double room = wanted;
        TrainCar met = null;
        for (TrainCar other : this.car.level().getEntitiesOfClass(TrainCar.class, this.car.getBoundingBox().inflate(wanted + 2.0d))) {
            double free = room(this.car, other, way, WRECK_GAP);
            // (one that has yet to take its step this tick will have moved by the time this one gets there)
            if (!other.hasMovedThisTick()) free += Math.max(0.0d, other.groundSpeed().dot(way));
            if (free < room) {
                room = Math.max(0.0d, free);
                met = other;
            }
        }

        double went = this.along(way, room);
        this.car.rollWheels(way.dot(CarCollision.forward(this.car)) * went);

        if (went < room - 1.0e-6d) this.speed = Vec3.ZERO;
        else if (met != null) this.runInto(met, way);
    }

    private void runInto(TrainCar other, Vec3 way) {
        double its = other.groundSpeed().dot(way);
        double closing = this.speed.dot(way) - its;
        if (closing <= 0.0d) return;

        if (!other.isDerailed()) {
            if (closing <= TrainCar.COUPLING_SPEED_LIMIT) {
                this.speed = way.scale(Math.max(0.0d, its));
                return;
            }
            TrainCrash.struckByWreck(other, closing);
        }
        Vec3 shared = way.scale(closing / 2.0d);
        this.speed = this.speed.subtract(shared);
        other.shove(shared);
    }

    private void slowDown() {
        Level level = this.car.level();
        boolean wet = !level.getFluidState(BlockPos.containing(this.car.getX(), this.car.getY() + 0.5d, this.car.getZ())).isEmpty();
        if (wet) this.fall = Math.min(this.fall, FASTEST_FALL_IN_LIQUID);

        double now = this.speed.length();
        if (now == 0.0d) return;
        double next = wet ? now * GRIP_IN_LIQUID : this.fall > 0.0d ? now * GRIP_IN_AIR : now * GRIP - DRAG;
        this.speed = next < STANDS ? Vec3.ZERO : this.speed.scale(next / now);
    }

    // ---- cars in the way -----------------------------------------------------------------------

    // how far a car reaches from its middle along a line that runs this way
    private static double reach(TrainCar car, Vec3 way) {
        Vec3 forward = CarCollision.forward(car);
        return Math.abs(forward.dot(way)) * car.getCarLength() / 2.0d
                + Math.abs(CarCollision.left(forward).dot(way)) * car.getCarWidth() / 2.0d;
    }

    // How far `car` can go straight on, this way, before it is within `gap` of `other`: below 0 if
    // it is that close already, and infinitely far if `other` is not in its way at all.
    public static double room(TrainCar car, TrainCar other, Vec3 way, double gap) {
        if (other == car || other.isRemoved()) return Double.POSITIVE_INFINITY;
        if (other.getY() >= car.getY() + car.getCarHeight() || car.getY() >= other.getY() + other.getCarHeight()) return Double.POSITIVE_INFINITY;

        Vec3 aside = CarCollision.left(way);
        double dx = other.getX() - car.getX(), dz = other.getZ() - car.getZ();
        double ahead = dx * way.x + dz * way.z;
        double across = Math.abs(dx * aside.x + dz * aside.z);
        if (ahead <= 0.0d || across >= reach(car, aside) + reach(other, aside) - 0.05d) return Double.POSITIVE_INFINITY;
        return ahead - reach(car, way) - reach(other, way) - gap;
    }

    // whether the two stand in each other
    public static boolean overlap(TrainCar car, TrainCar other) {
        Vec3 forward = CarCollision.forward(car);
        return room(car, other, forward, 0.0d) < 0.0d || room(car, other, forward.scale(-1.0d), 0.0d) < 0.0d;
    }

    // ---- the ground, and blocks in the way -------------------------------------------------------

    // Moves it this way as far as the blocks there allow, but no further than `most`. Returns how
    // far that was.
    private double along(Vec3 way, double most) {
        double x = this.car.getX(), y = this.car.getY(), z = this.car.getZ();
        double went = 0.0d;

        while (went < most - 1.0e-9d) {
            double piece = Math.min(PIECE, most - went);
            double nextX = x + way.x * piece, nextZ = z + way.z * piece;

            double up = 0.0d;
            while (up <= CLIMBS && !this.fits(nextX, y + up, nextZ)) up += this.fall == 0.0d ? CLIMBS_BY : CLIMBS + 1.0d;
            if (up > CLIMBS) break;

            x = nextX;
            y += up;
            z = nextZ;
            went += piece;
        }
        if (went > 0.0d) this.car.standLoose(x, y, z);
        return went;
    }

    private interface BoxCheck {
        // false: there is no need to look any further
        boolean look(AABB block, AABB part);
    }

    // Goes through the blocks that are where the car would be with its middle at
    // (x, z), between two heights. The car is taken as a row of small boxes from end to end.
    private void look(double x, double z, double bottom, double top, BoxCheck check) {
        Level level = this.car.level();
        Vec3 forward = CarCollision.forward(this.car);
        double end = this.car.getCarLength() / 2.0d - HALF_PATH;
        int parts = Mth.ceil(2.0d * end / (2.0d * HALF_PATH));

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= parts; i++) {
            double at = -end + 2.0d * end * i / parts;
            double partX = x + forward.x * at, partZ = z + forward.z * at;
            AABB part = new AABB(partX - HALF_PATH, bottom, partZ - HALF_PATH, partX + HALF_PATH, top, partZ + HALF_PATH);

            // (one lower as well: a fence is higher than its block)
            for (int by = Mth.floor(bottom) - 1; by <= Mth.floor(top); by++) {
                for (int bx = Mth.floor(part.minX); bx <= Mth.floor(part.maxX); bx++) {
                    for (int bz = Mth.floor(part.minZ); bz <= Mth.floor(part.maxZ); bz++) {
                        BlockState state = level.getBlockState(pos.set(bx, by, bz));
                        if (state.isAir()) continue;
                        boolean track = state.getBlock() instanceof TrackBlock || state.getBlock() instanceof TrackFillerBlock;
                        VoxelShape shape = track ? TRACK : state.getCollisionShape(level, pos);
                        if (shape.isEmpty()) continue;
                        for (AABB box : shape.toAabbs()) {
                            if (!check.look(box.move(pos), part)) return;
                        }
                    }
                }
            }
        }
    }

    private boolean fits(double x, double y, double z) {
        boolean[] fits = {true};
        this.look(x, z, y + WHEELS + 0.01d, y + this.car.getCarHeight() - 0.1d, (block, part) -> fits[0] = !block.intersects(part));
        return fits[0];
    }

    // lets it fall, until its wheels are on the ground under any part of it
    private void drop() {
        double x = this.car.getX(), y = this.car.getY(), z = this.car.getZ();
        double down = Math.min(FASTEST_FALL, this.fall + GRAVITY);

        double[] ground = {Double.NEGATIVE_INFINITY};
        this.look(x, z, y + WHEELS - down, y + WHEELS + 0.01d, (block, part) -> {
            if (block.maxY <= y + WHEELS + 1.0e-3d && block.maxX > part.minX && block.minX < part.maxX && block.maxZ > part.minZ && block.minZ < part.maxZ) {
                ground[0] = Math.max(ground[0], block.maxY - WHEELS);
            }
            return true;
        });

        if (ground[0] >= y - down) {
            // (it stands on something, or has just come down on it)
            double last = Math.max(0.0d, y - ground[0]);
            if (last > 1.0e-6d) this.car.standLoose(x, ground[0], z);
            if (this.fall > 0.0d) this.land(this.fallen + last);
            this.fall = 0.0d;
            this.fallen = 0.0d;
        } else {
            this.car.standLoose(x, y - down, z);
            this.fall = down;
            this.fallen += down;
        }
    }

    // whoever is in it is hurt as by any fall
    private void land(double height) {
        Level level = this.car.level();
        for (Entity rider : this.car.getPassengers()) rider.causeFallDamage((float) height, 1.0f, level.damageSources().fall());
        if (height > HEARD_FALL) {
            level.playSound(null, this.car.getX(), this.car.getY() + 0.5d, this.car.getZ(), SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 1.0f, 0.5f);
        }
    }
}
