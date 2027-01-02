package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.OreCar;
import com.ashenlight.ashenrail.traincarvariants.TankCar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.HoneyBottleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// What a derailed car loses of what it holds. Server only.
//
// An ore car throws it all out at once, wherever it is. A tank car leaks where it comes to rest: a
// source of its liquid for every full bucket it held, in and around the car, which flows from there.
// A potion becomes a cloud, as a lingering one does. (What is in a box car stays in it.)
public final class CargoSpill {
    private CargoSpill() {}

    // ---- an ore car ----------------------------------------------------------------------------

    // this many pieces a tick, in whole stacks: a full car is empty in a second and a half
    private static final int PIECES_A_TICK = OreCar.MAX_CARGO / 30;
    // in blocks per tick
    private static final double ORE_ASIDE = 0.14d, ORE_UP = 0.22d;
    // (further from the car than this, or it would lie in it)
    private static final double ORE_CLEAR = 0.25d;

    public static void ore(OreCar car) {
        if (!(car.level() instanceof ServerLevel level)) return;
        ItemStack piece = car.getCargo();
        int pieces = Math.min(car.getCargoAmount(), Math.max(piece.getMaxStackSize(), PIECES_A_TICK));
        if (piece.isEmpty() || pieces <= 0) return;

        Vec3 forward = CarCollision.forward(car), left = CarCollision.left(forward);
        for (int out = pieces; out > 0; out -= piece.getMaxStackSize()) {
            // over its edge to both sides, or out of the top of it when it lies on one
            double side = Math.abs(car.getTipped()) > 45.0f ? Math.signum(car.getTipped()) : level.random.nextBoolean() ? 1.0d : -1.0d;
            double along = (level.random.nextDouble() - 0.5d) * car.getCarLength() * 0.8d;
            double across = side * (car.getWidthNow() / 2.0d + ORE_CLEAR);
            Vec3 speed = car.groundSpeed().scale(0.5d)
                    .add(left.scale(side * ORE_ASIDE * (0.4d + level.random.nextDouble())))
                    .add(forward.scale((level.random.nextDouble() - 0.5d) * ORE_ASIDE));

            level.addFreshEntity(newItem(level, piece.copyWithCount(Math.min(out, piece.getMaxStackSize())),
                    car.position().add(forward.scale(along)).add(left.scale(across)).add(0.0d, car.getHeightNow() * 0.7d, 0.0d),
                    speed.add(0.0d, ORE_UP * level.random.nextDouble(), 0.0d)));
        }
        car.setCargo(piece, car.getCargoAmount() - pieces);
        if (car.tickCount % 3 == 0) sound(car, SoundEvents.GRAVEL_BREAK, 0.7f);
    }

    private static ItemEntity newItem(ServerLevel level, ItemStack stack, Vec3 at, Vec3 speed) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, stack, speed.x, speed.y, speed.z);
        item.setDefaultPickUpDelay();
        return item;
    }

    // ---- a tank car ----------------------------------------------------------------------------

    // how long a cloud of potion stays, in ticks; how far it reaches, in blocks, from a tank with a
    // little in it, and from a full one
    private static final int CLOUD_TICKS = 60 * 20;
    private static final float CLOUD_LEAST = 2.0f, CLOUD_MOST = 4.0f;
    // what a bottle of honey is of a block of it, and one of experience in points, as in the game
    private static final int BOTTLES_IN_HONEY_BLOCK = 4;

    public static void tank(TankCar car) {
        if (!(car.level() instanceof ServerLevel level)) return;
        TankLiquid liquid = car.getLiquid();
        int units = car.getCargoAmount();
        car.setLiquid(TankLiquid.NONE, 0);
        if (liquid.isNone() || units <= 0) return;

        FluidStack fluid = liquid.getFluid();
        ItemStack full = liquid.getFull();
        int bottles = units / TankLiquid.UNITS_IN_BOTTLE;
        // (potions are a fluid to some mods, which says which one in the same way as a bottle does)
        CompoundTag potion = full.getItem() instanceof PotionItem ? full.getTag() : fluid.getTag();

        if (potion != null && (PotionUtils.getPotion(potion) != Potions.EMPTY || !PotionUtils.getCustomEffects(potion).isEmpty())) {
            cloud(level, car, potion, units / (float) TankCar.MAX_UNITS);
        } else if (!fluid.isEmpty()) {
            pour(level, car, fluid, units);
        } else if (full.getItem() instanceof SolidBucketItem solid) {
            // powder snow
            BlockState block = solid.getBlock().defaultBlockState();
            fill(level, car, block, units / TankLiquid.UNITS_IN_BUCKET);
            splash(level, car, block, SoundEvents.POWDER_SNOW_PLACE);
        } else if (full.getItem() instanceof HoneyBottleItem) {
            fill(level, car, Blocks.HONEY_BLOCK.defaultBlockState(), bottles / BOTTLES_IN_HONEY_BLOCK);
            splash(level, car, Blocks.HONEY_BLOCK.defaultBlockState(), SoundEvents.HONEY_BLOCK_BREAK);
        } else if (full.getItem() instanceof ExperienceBottleItem) {
            int points = 0;
            for (int i = 0; i < bottles; i++) points += 3 + level.random.nextInt(5) + level.random.nextInt(5);
            ExperienceOrb.award(level, car.position().add(0.0d, car.getHeightNow(), 0.0d), points);
            sound(car, SoundEvents.SPLASH_POTION_BREAK, 0.8f);
        } else {
            // milk, and whatever else is no block in the world
            splash(level, car, Blocks.SNOW_BLOCK.defaultBlockState(), SoundEvents.BUCKET_EMPTY);
        }
    }

    private static void cloud(ServerLevel level, TankCar car, CompoundTag potion, float share) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, car.getX(), car.getY() + TrainCar.WHEELS, car.getZ());
        cloud.setDuration(CLOUD_TICKS);
        cloud.setRadius(CLOUD_LEAST + (CLOUD_MOST - CLOUD_LEAST) * share);
        // (it stays as large as it is, whoever walks into it)
        cloud.setRadiusPerTick(0.0f);
        cloud.setRadiusOnUse(0.0f);
        cloud.setWaitTime(10);
        cloud.setPotion(PotionUtils.getPotion(potion));
        for (MobEffectInstance effect : PotionUtils.getCustomEffects(potion)) cloud.addEffect(new MobEffectInstance(effect));
        if (potion.contains(PotionUtils.TAG_CUSTOM_POTION_COLOR, CompoundTag.TAG_ANY_NUMERIC)) cloud.setFixedColor(potion.getInt(PotionUtils.TAG_CUSTOM_POTION_COLOR));
        level.addFreshEntity(cloud);
        sound(car, SoundEvents.SPLASH_POTION_BREAK, 0.8f);
    }

    private static void pour(ServerLevel level, TankCar car, FluidStack fluid, int units) {
        SoundEvent sound = fluid.getFluid().getFluidType().getSound(fluid, SoundActions.BUCKET_EMPTY);
        if (sound == null) sound = SoundEvents.BUCKET_EMPTY;

        // (water in the Nether)
        if (fluid.getFluid().getFluidType().isVaporizedOnPlacement(level, car.blockPosition(), fluid)) {
            for (BlockPos pos : places(level, car, units / TankLiquid.UNITS_IN_BUCKET)) fluid.getFluid().getFluidType().onVaporize(null, level, pos, fluid);
            return;
        }

        FluidState source = fluid.getFluid().getFluidType().getStateForPlacement(level, car.blockPosition(), fluid);
        BlockState block = source.createLegacyBlock();
        int buckets = units / TankLiquid.UNITS_IN_BUCKET;
        if (buckets > 0) {
            fill(level, car, block, buckets);
        } else if (fluid.getFluid() instanceof FlowingFluid flowing) {
            // (less than a bucket is a puddle, which is soon gone)
            fill(level, car, flowing.getFlowing(4, false).createLegacyBlock(), 1);
        }
        splash(level, car, block, sound);
    }

    private static void fill(ServerLevel level, TankCar car, BlockState block, int count) {
        if (block.isAir()) return;
        for (BlockPos pos : places(level, car, count)) {
            BlockState there = level.getBlockState(pos);
            if (!there.isAir() && there.getFluidState().isEmpty()) level.destroyBlock(pos, true);
            level.setBlock(pos, block, Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    // how far beside the car a block may still be, from its middle, and how high above the ground
    private static final double BESIDE = 0.3d;
    private static final int UP_TO = 4;

    // where to put this many blocks: free places in and right beside the car, the lowest first, and
    // from its middle outward
    private static List<BlockPos> places(ServerLevel level, TankCar car, int count) {
        Vec3 forward = CarCollision.forward(car), left = CarCollision.left(forward);
        double halfLength = car.getCarLength() / 2.0d, halfWidth = car.getWidthNow() / 2.0d + BESIDE;
        BlockPos middle = BlockPos.containing(car.getX(), car.getY() + TrainCar.WHEELS + 0.01d, car.getZ());
        int reach = (int) Math.ceil(halfLength + halfWidth);

        List<BlockPos> free = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, 0, -reach), middle.offset(reach, UP_TO - 1, reach))) {
            Vec3 from = Vec3.atCenterOf(pos).subtract(car.position());
            if (Math.abs(from.dot(forward)) > halfLength || Math.abs(from.dot(left)) > halfWidth) continue;
            if (level.isInWorldBounds(pos) && isFree(level.getBlockState(pos))) free.add(pos.immutable());
        }
        free.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(pos -> pos.distSqr(middle)));
        return free.subList(0, Math.min(count, free.size()));
    }

    // air, and what one builds over without breaking it: grass, a layer of snow, a liquid that flows
    private static boolean isFree(BlockState state) {
        return state.isAir() || state.canBeReplaced() && !state.getFluidState().isSource();
    }

    private static void splash(ServerLevel level, TankCar car, BlockState of, SoundEvent sound) {
        if (!of.isAir()) {
            Vec3 forward = CarCollision.forward(car);
            for (int i = -2; i <= 2; i++) {
                Vec3 at = car.position().add(forward.scale(i * car.getCarLength() / 5.0d));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, of), at.x, at.y + 1.0d, at.z, 12, 0.6d, 0.4d, 0.6d, 0.15d);
            }
        }
        sound(car, sound, 0.7f);
    }

    private static void sound(TrainCar car, SoundEvent sound, float pitch) {
        car.level().playSound(null, car.getX(), car.getY() + 1.0d, car.getZ(), sound, SoundSource.NEUTRAL, 1.0f, pitch);
    }
}
