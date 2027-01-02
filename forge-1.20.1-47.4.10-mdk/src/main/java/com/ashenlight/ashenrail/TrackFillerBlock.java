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
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

// The stand-in for a curved piece of track. A curve is not made of track blocks, so these sit
// underneath it instead: as thin as a track, there to be walked on, to stop other blocks being
// built through the rails, and to be broken - breaking one removes its curve. They look like the
// part of the curve that runs over them (see TrackCurveModel).
//
// One filler per curve is the anchor. Only the anchor has a block entity, which has the shape of
// the whole curve.
//
// The anchor of a curve of powered track also has whether the curve is live, for its lamps.
//
// A curve can climb: then each filler is as high in its block as the track is there, in steps.
//
// Redstone reaches a curve of powered track through any of its fillers: see TrackPower.
public class TrackFillerBlock extends Block implements EntityBlock, LiquidBlockContainer {
    public static final BooleanProperty ANCHOR = BooleanProperty.create("anchor");
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    // (the same in all the blocks of a curve)
    public static final EnumProperty<BallastKind> BALLAST = TrackBlock.BALLAST;
    // how high the track lies over the bottom of the block, in eighths of a block
    public static final int STEPS = 8;
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 0, STEPS - 1);

    private static final VoxelShape[] SHAPES = atEachHeight(TrackBlock.SHAPE_BOX);

    // a shape that is made for track on the ground, for each height
    static VoxelShape[] atEachHeight(VoxelShape shape) {
        VoxelShape[] shapes = new VoxelShape[STEPS];
        for (int height = 0; height < STEPS; height++) shapes[height] = shape.move(0.0d, (double) height / STEPS, 0.0d);
        return shapes;
    }

    // how high the track in this block lies, or 0 if that is no block of a curve
    static int heightOf(BlockState state) {
        return state.getBlock() instanceof TrackFillerBlock ? state.getValue(HEIGHT) : 0;
    }

    public TrackFillerBlock() {
        super(BlockBehaviour.Properties.of()
                .noOcclusion()
                .strength(1.5f)
                .sound(SoundType.NETHERITE_BLOCK)
                .pushReaction(PushReaction.BLOCK)
                .noLootTable());

        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(ANCHOR, false)
                .setValue(POWERED, false)
                .setValue(BALLAST, BallastKind.NONE)
                .setValue(HEIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ANCHOR, POWERED, BALLAST, HEIGHT);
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
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(HEIGHT)];
    }

    // ballast makes it solid further out than its own block (see TrackBallast)
    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return TrackBallast.isOn(state) ? TrackBallast.solid(state) : super.getCollisionShape(state, level, pos, context);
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
        TrackCurveBlockEntity curve = level instanceof Level here ? TrackCurveBlockEntity.over(here, pos) : null;
        return curve == null ? ItemStack.EMPTY : new ItemStack(AshenRail.trackItem(curve.getMaterial(), curve.isElectrified()));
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
