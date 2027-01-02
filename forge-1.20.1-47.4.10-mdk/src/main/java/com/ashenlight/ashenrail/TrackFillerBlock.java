package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// The stand-in for a curved piece of track. A curve is not made of track blocks, so these sit
// underneath it instead: invisible, as thin as a track, there to be walked on, to stop other
// blocks being built through the rails, and to be broken - breaking one removes its curve.
//
// One filler per curve is the anchor. Only the anchor has a block entity, and that block
// entity is what draws the whole curve.
//
// The fillers remember what track the curve was laid with - its sleepers, and whether it is
// powered track - which is what the curve is drawn as and what it gives back when broken. The
// anchor of a curve of powered track also has whether the curve is live, for its lamps.
//
// Redstone reaches a curve of powered track through any of its fillers: see TrackPower.
public class TrackFillerBlock extends Block implements EntityBlock, LiquidBlockContainer {
    public static final BooleanProperty ANCHOR = BooleanProperty.create("anchor");
    public static final BooleanProperty ELECTRIFIED = BooleanProperty.create("electrified");
    public static final EnumProperty<TrackMaterial> MATERIAL = EnumProperty.create("material", TrackMaterial.class);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    // (the same in all the blocks of a curve)
    public static final BooleanProperty BALLAST = TrackBlock.BALLAST;

    public TrackFillerBlock() {
        super(BlockBehaviour.Properties.of()
                .noOcclusion()
                .strength(1.5f)
                .sound(SoundType.NETHERITE_BLOCK)
                .pushReaction(PushReaction.BLOCK)
                .noLootTable());

        // (what a curve was before curves knew these things: oak, with no third rail)
        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(ANCHOR, false)
                .setValue(ELECTRIFIED, false)
                .setValue(MATERIAL, TrackMaterial.OAK)
                .setValue(POWERED, false)
                .setValue(BALLAST, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ANCHOR, ELECTRIFIED, MATERIAL, POWERED, BALLAST);
    }

    // (a liquid flows round it, as it does round track: see TrackBlock)
    @Override
    public boolean canPlaceLiquid(BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluidState) {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return TrackBlock.SHAPE_BOX;
    }

    // ballast makes it solid further out than its own block (see TrackBallast)
    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BALLAST) ? TrackBallast.solid(state) : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return TrackBallast.dig(state, level, pos, player, hand);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(ANCHOR) ? new TrackCurveBlockEntity(pos, state) : null;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, BlockGetter level, BlockPos pos, Player player) {
        return new ItemStack(AshenRail.trackItem(state.getValue(MATERIAL), state.getValue(ELECTRIFIED)));
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide) TrackPower.changedAt(level, pos);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // handled here, while we still know who broke it, so creative players get no drops
        TrackGraph graph = TrackGraph.get(level);
        if (graph != null) {
            TrackCurve curve = graph.curveAt(pos);
            if (curve != null) {
                graph.removeCurve(level, curve.id, player.isCreative() ? null : Vec3.atCenterOf(pos));
            }
        }

        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            // anything else that destroys a filler (an explosion, a command) takes the curve too
            TrackGraph graph = TrackGraph.get(level);
            if (graph != null) {
                TrackCurve curve = graph.curveAt(pos);
                if (curve != null) {
                    graph.removeCurve(level, curve.id, Vec3.atCenterOf(pos));
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
