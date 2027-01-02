package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

// Oil in the world. Whoever is in it sees next to nothing and feels sick, until a few seconds after
// they have got out.
public class OilBlock extends LiquidBlock {
    // How long the nausea lasts from the last time it was given, in ticks, and how little of it is
    // left when it is given again. (The view only sways while there are more than 60 left.)
    private static final int NAUSEA = 160, GIVEN_AGAIN = 100;
    // and the same of the blindness. (It lifts in its last 20.)
    private static final int BLINDNESS = 120, BLINDED_AGAIN = 100;

    // Two thirds as often as water is heard to flow, as each sound of it lasts longer: in a large puddle
    // they would run into one noise. And somewhat deeper.
    private static final int HEARD_EVERY = 96;
    private static final float LOWEST_PITCH = 0.7f, HIGHEST_PITCH = 1.1f;

    public OilBlock(Properties properties) {
        super(AshenRail.OIL, properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // (this is asked for the whole block, and also of someone who is only above the oil in it)
        if (level.isClientSide || !(entity instanceof Player player) || !player.isInFluidType(AshenRail.OIL_TYPE.get())) return;

        give(player, MobEffects.CONFUSION, NAUSEA, GIVEN_AGAIN);
        give(player, MobEffects.BLINDNESS, BLINDNESS, BLINDED_AGAIN);
    }

    private static void give(Player player, MobEffect effect, int ticks, int again) {
        MobEffectInstance has = player.getEffect(effect);
        if (has == null || has.endsWithin(again)) player.addEffect(new MobEffectInstance(effect, ticks, 0, true, false, true));
    }

    // client: it is heard where it flows
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        super.animateTick(state, level, pos, random);
        FluidState oil = state.getFluidState();
        if (oil.isSource() || oil.getValue(FlowingFluid.FALLING) || random.nextInt(HEARD_EVERY) != 0) return;
        level.playLocalSound(pos.getX() + 0.5d, pos.getY() + 0.5d, pos.getZ() + 0.5d, AshenRail.OIL_FLOW_SOUND.get(), SoundSource.BLOCKS,
                0.75f + random.nextFloat() * 0.25f, Mth.lerp(random.nextFloat(), LOWEST_PITCH, HIGHEST_PITCH), false);
    }
}
