package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

// Train track with a third rail down its middle, which electric locomotives take their power
// from (see ElectricLocomotive). Redstone switches it on, and the lamps on the third rail are
// lit while it is on: TrackPower works out which tracks are.
//
// In every other way it is train track: it joins up with plain track, and trains run on it.
public class PoweredTrackBlock extends TrackBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public PoweredTrackBlock(TrackMaterial material) {
        super(material);
        this.registerDefaultState(this.defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED);
    }

    // whether the block here is powered track with power on it
    public static boolean isLive(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;

        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof PoweredTrackBlock && state.getValue(POWERED);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide) TrackPower.refreshLines(level, pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);

        // (its own lamps going on or off is not a track being laid)
        if (!level.isClientSide && !isSameTrack(oldState, state)) {
            TrackPower.refreshLines(level, pos, state);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);

        // taken up, or turned another way: the line it was part of is in two now
        if (!level.isClientSide && !isSameTrack(state, newState)) {
            TrackPower.refreshLines(level, pos, state);
        }
    }
}
