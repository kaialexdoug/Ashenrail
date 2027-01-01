package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

// Oil in the world. Whoever is in it feels sick, until a few seconds after they have got out.
public class OilBlock extends LiquidBlock {
    // How long the nausea lasts from the last time it was given, in ticks, and how little of it is
    // left when it is given again. (The view only sways while there are more than 60 left.)
    private static final int NAUSEA = 160, GIVEN_AGAIN = 100;

    public OilBlock(Properties properties) {
        super(AshenRail.OIL, properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // (this is asked for the whole block, and also of someone who is only above the oil in it)
        if (level.isClientSide || !(entity instanceof Player player) || !player.isInFluidType(AshenRail.OIL_TYPE.get())) return;

        MobEffectInstance nausea = player.getEffect(MobEffects.CONFUSION);
        if (nausea == null || nausea.endsWithin(GIVEN_AGAIN)) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, NAUSEA, 0, true, false, true));
        }
    }
}
