package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

// Train track. A block of it has one track running through its middle (see TrackShape) - or
// two that cross there: the track it was laid as, and a track laid across that afterwards.
// The two are not joined. A train on one of them rolls over the other and stays on its own.
public class TrackBlock extends Block implements LiquidBlockContainer {

    protected static final VoxelShape SHAPE_BOX = Block.box(0.0d, 0.0d, 0.0d, 16.0d, 2.0d, 16.0d);
    // Saved as "axis", the name the old two-way property had, with the same "x" and "z" values:
    // track laid before diagonals existed keeps its direction when an old world is loaded.
    public static final EnumProperty<TrackShape> SHAPE = EnumProperty.create("axis", TrackShape.class);
    // the track that was laid across this one, if one was (track from before there were
    // crossings has none)
    public static final EnumProperty<TrackCross> CROSS = EnumProperty.create("cross", TrackCross.class);
    // the switch lever beside it, if a junction begins at one of its ends. The track graph
    // keeps this up to date (see the levers in TrackGraph); nothing else needs to set it.
    public static final EnumProperty<TrackLever> LEVER = EnumProperty.create("lever", TrackLever.class);
    // the ballast it lies on, if it does (see TrackBallast)
    public static final EnumProperty<BallastKind> BALLAST = EnumProperty.create("ballast", BallastKind.class);

    // what its sleepers are made of: there is a track for each material, alike in all else
    public final TrackMaterial material;

    public TrackBlock(TrackMaterial material) {
        super(BlockBehaviour.Properties.of()
                .noOcclusion()
                .strength(1.5f)
                .sound(SoundType.NETHERITE_BLOCK));

        this.material = material;

        // north as default
        this.registerDefaultState(this.getStateDefinition().any()
                .setValue(SHAPE, TrackShape.Z)
                .setValue(CROSS, TrackCross.NONE)
                .setValue(LEVER, TrackLever.NONE)
                .setValue(BALLAST, BallastKind.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SHAPE, CROSS, LEVER, BALLAST);
    }

    // A liquid does not wash it away, and there is no room for one in it: it flows round it. (Or
    // what a derailed tank car spills would take the line with it.)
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

    // ---- the tracks in a block -------------------------------------------------------------

    // every way track runs through a block: no way if it is not track, two at a crossing
    public static List<TrackShape> shapes(BlockState state) {
        if (!(state.getBlock() instanceof TrackBlock)) return List.of();

        TrackShape across = state.getValue(CROSS).shape;
        return across == null ? List.of(state.getValue(SHAPE)) : List.of(state.getValue(SHAPE), across);
    }

    // whether a block is track with a track in it that runs this way
    public static boolean runs(BlockState state, TrackShape shape) {
        return state.getBlock() instanceof TrackBlock
                && (state.getValue(SHAPE) == shape || state.getValue(CROSS).shape == shape);
    }

    public static boolean isCrossing(BlockState state) {
        return state.getBlock() instanceof TrackBlock && state.getValue(CROSS) != TrackCross.NONE;
    }

    // This track with another laid across it, running the way `shape` does: the same block,
    // with the second track in it. `with`: the track block the second one is laid with. Powered
    // track laid across plain track makes the block powered track (with the sleepers it had),
    // so that the crossing does not break the line the third rail's power runs along.
    //
    // Null if no track can be laid across this one that way: two cross here already, or it
    // runs that way itself.
    public static BlockState crossed(BlockState state, TrackShape shape, Block with) {
        if (!(state.getBlock() instanceof TrackBlock track)) return null;
        if (state.getValue(CROSS) != TrackCross.NONE || state.getValue(SHAPE) == shape) return null;

        BlockState crossed = state;
        if (with instanceof PoweredTrackBlock && !(track instanceof PoweredTrackBlock)) {
            crossed = AshenRail.trackBlock(track.material, true).defaultBlockState()
                    .setValue(SHAPE, state.getValue(SHAPE))
                    .setValue(LEVER, state.getValue(LEVER))
                    .setValue(BALLAST, state.getValue(BALLAST));
        }
        return crossed.setValue(CROSS, TrackCross.of(shape));
    }

    // whether two block states are the same kind of track, with the same tracks in it
    protected static boolean isSameTrack(BlockState a, BlockState b) {
        return a.getBlock() instanceof TrackBlock && a.is(b.getBlock())
                && a.getValue(SHAPE) == b.getValue(SHAPE) && a.getValue(CROSS) == b.getValue(CROSS);
    }

    // ---- placing ---------------------------------------------------------------------------

    // The track runs the way the player is looking, snapped to the nearest 45 degrees. Put
    // down on a track (see canBeReplaced), it is laid across that one.
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        TrackShape shape = TrackShape.fromYaw(context.getRotation());

        BlockState there = context.getLevel().getBlockState(context.getClickedPos());
        if (there.getBlock() instanceof TrackBlock) return crossed(there, shape, this);

        return this.defaultBlockState().setValue(SHAPE, shape);
    }

    // A track block set down on top of a track, by someone looking across it, does not go
    // beside it: it is laid across it, in the same block. (The track item only places a block
    // on a track for a player who is sneaking - see TrackItem.)
    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        if (context.getItemInHand().getItem() instanceof TrackItem item && context.getClickedFace() == Direction.UP) {
            return crossed(state, TrackShape.fromYaw(context.getRotation()), item.getBlock()) != null;
        }
        return super.canBeReplaced(state, context);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE_BOX;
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

    // a crossing is two tracks, and gives two back. And the ballast under a track comes with it.
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (isCrossing(state)) {
            for (ItemStack stack : List.copyOf(drops)) drops.add(stack.copy());
        }
        if (TrackBallast.isOn(state)) drops.add(state.getValue(BALLAST).stack(1));
        return drops;
    }

    // ---- making the segments ---------------------------------------------------------------
    //
    // The game calls onRemove and then onPlace whenever the block here changes at all: when
    // track is laid or taken up, but also when a second track is laid across this one, when
    // powered track takes the place of plain track at a crossing, and when the lamps of a
    // powered track go on or off. A track that is in the block before and after has not
    // changed, and keeps the run it is part of; only the others are told to the track graph.

    // onPlace rather than setPlacedBy: it also runs for track laid by the linking tool and by
    // commands, which never have a placer.
    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);

        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return;

        for (TrackShape shape : shapes(state)) {
            if (!runs(oldState, shape)) graph.path(level, pos, shape);
        }
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // curves hanging off this block go with it. taking them out here, while we still know
        // who is breaking it, is what stops creative players being showered in track items.
        TrackGraph graph = TrackGraph.get(level);
        if (graph != null && player.isCreative()) {
            graph.removeCurvesTouching(level, pos, null, null);
        }

        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        TrackGraph graph = TrackGraph.get(level);
        if (graph != null) {
            for (TrackShape shape : shapes(state)) {
                if (!runs(newState, shape)) graph.remove(level, pos, shape);
            }

            // no track is left here: if a curve runs over this block all the same, the bare
            // ground is that curve's from now on
            if (!(newState.getBlock() instanceof TrackBlock)) graph.reclaimLater(level, List.of(pos));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
