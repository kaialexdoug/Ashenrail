package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.ToolActions;

// The ballast a track lies on: which tracks have it, and how solid it is. A block of track has it in its
// state, and a curve in those of all its blocks (see TrackBlock.BALLAST). It is laid with blocks of ballast
// (BallastItem) and taken out again with a shovel. What it looks like is in TrackBallastModel.
public final class TrackBallast {
    // In pixels, from the middle of the track: how wide its top is, and how much wider it is at the
    // bottom, one block further down.
    public static final double TOP_WIDTH = 15.0d, SPREAD = 12.0d;

    // ---- how solid it is -------------------------------------------------------------------
    //
    // The mound reaches into the blocks beside and below the track, but it takes no room there: the track is
    // solid that far outside its own block, as a fence is above its own. Whatever is in those blocks stays,
    // and can be built there later. One walks up its sides as on stairs.
    //
    // The game finds such a shape only from the blocks that share a side with the track's own, and only if it
    // reaches no further than those. So nothing here is in the blocks at its corners: whoever walked in there
    // would be inside the ballast before the game knew of it, and would have to crawl.

    // half as high as the track: low enough to walk up from any side
    private static final double HALFWAY = -7.0d;

    // under each kind of track, by the way it runs and the way the track across it runs (see solid)
    private static final VoxelShape[][] UNDER_TRACK = new VoxelShape[TrackShape.values().length][TrackCross.values().length];
    // Under a block of a curve, which does not know which way the curve runs there: for each height that
    // it can have (see TrackFillerBlock).
    private static final VoxelShape[] UNDER_CURVE = TrackFillerBlock.atEachHeight(mound(8.0d, 8.0d, 18.0d, 18.0d));

    private static VoxelShape mound(TrackShape way) {
        return switch (way) {
            case Z -> mound(TOP_WIDTH, 8.0d, 21.0d, 14.0d);
            case X -> mound(8.0d, TOP_WIDTH, 14.0d, 21.0d);
            // (a line of these touches at the corners: the blocks beside it are nearly full)
            default -> mound(19.0d, 19.0d, 24.0d, 24.0d);
        };
    }

    // Like stairs: how far the top reaches from the middle of the block, and the step around it. (Beside the
    // block the top is a little narrower than the step, so that there is a step at its ends as well.)
    private static VoxelShape mound(double topX, double topZ, double stepX, double stepZ) {
        return Shapes.or(TrackBlock.SHAPE_BOX, box(8.0d, 8.0d, 0.0d),
                box(topX, 5.0d, 0.0d), box(5.0d, topZ, 0.0d),
                box(stepX, 8.0d, HALFWAY), box(8.0d, stepZ, HALFWAY));
    }

    private static VoxelShape box(double x, double z, double top) {
        return Block.box(8.0d - x, -16.0d, 8.0d - z, 8.0d + x, top, 8.0d + z);
    }

    // the shape of a track with its ballast
    public static VoxelShape solid(BlockState state) {
        if (!(state.getBlock() instanceof TrackBlock)) return UNDER_CURVE[state.getValue(TrackFillerBlock.HEIGHT)];

        TrackShape way = state.getValue(TrackBlock.SHAPE);
        TrackCross cross = state.getValue(TrackBlock.CROSS);
        VoxelShape[] known = UNDER_TRACK[way.ordinal()];
        if (known[cross.ordinal()] == null) {
            known[cross.ordinal()] = cross.shape == null ? mound(way) : Shapes.or(mound(way), mound(cross.shape));
        }
        return known[cross.ordinal()];
    }

    // ---- laying it and taking it away ------------------------------------------------------

    public static boolean isOn(BlockState state) {
        return state.hasProperty(TrackBlock.BALLAST) && state.getValue(TrackBlock.BALLAST) != BallastKind.NONE;
    }

    private static TrackCurve curveAt(Level level, BlockPos pos) {
        TrackGraph graph = TrackGraph.get(level);
        return graph == null ? null : graph.curveAt(pos);
    }

    // how many blocks of track have their ballast laid and taken away together: one, or as many as a
    // curve is long
    public static int length(Level level, BlockPos pos) {
        TrackCurve curve = curveAt(level, pos);
        return curve == null ? 1 : curve.blockLength();
    }

    public static void set(Level level, BlockPos pos, BallastKind ballast) {
        TrackCurve curve = curveAt(level, pos);
        if (curve != null) {
            TrackGraph.get(level).setBallast(level, curve, ballast);
        } else if (level.getBlockState(pos).hasProperty(TrackBlock.BALLAST)) {
            level.setBlock(pos, level.getBlockState(pos).setValue(TrackBlock.BALLAST, ballast), Block.UPDATE_ALL);
        }
    }

    // what is under the track here comes out, for whoever takes it out (in creative mode it is just gone)
    static void takeUp(Level level, BlockPos pos, Player player) {
        BlockState state = level.getBlockState(pos);
        if (!isOn(state)) return;

        int blocks = length(level, pos);
        if (!player.isCreative()) giveBack(level, pos, state.getValue(TrackBlock.BALLAST), blocks);
        set(level, pos, BallastKind.NONE);
    }

    // so many blocks of ballast, as items that lie where the track is
    static void giveBack(Level level, BlockPos pos, BallastKind ballast, int blocks) {
        for (int left = blocks; left > 0; left -= 64) Block.popResource(level, pos, ballast.stack(Math.min(left, 64)));
    }

    // A track was right-clicked: a shovel takes its ballast out, and wears as much as the ballast is long.
    public static InteractionResult dig(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        ItemStack shovel = player.getItemInHand(hand);
        if (!isOn(state) || !shovel.canPerformAction(ToolActions.SHOVEL_DIG)) return InteractionResult.PASS;

        if (!level.isClientSide) {
            int length = length(level, pos);
            takeUp(level, pos, player);
            shovel.hurtAndBreak(length, player, digger -> digger.broadcastBreakEvent(hand));
            level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0f, 0.8f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
