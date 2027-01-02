package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

// Which powered train track has power on it. All of this is the server's: clients are only
// told which lamps are lit.
//
// Redstone switches powered track on the way it does a powered rail. A track that redstone
// reaches is live, and so are the next REACH powered tracks along the line on either side of
// it; plain track, a gap or a turn ends the line. Redstone reaches a track when it reaches the
// track's own block or the block the track rests on - so a torch, a lever or a redstone block
// may be beside the track, under it, or against the block under it.
//
// Where two tracks cross in a block of powered track, the block is part of both lines, and is
// live when it is live as part of either. It does not pass the power of one line on to the
// other: only redstone that reaches the crossing itself switches on both.
//
// A curve laid with powered track is all one piece. Redstone reaches it through any of the
// unseen blocks that stand in for it (see TrackFillerBlock), in the same way. A curve that
// redstone reaches is live, and passes the power on to the tracks it joins as if redstone
// reached them; and a curve is live when a track it joins is.
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public class TrackPower {
    // how many tracks beyond itself, each way, a track that redstone reaches switches on (as
    // many as a powered rail does)
    public static final int REACH = 8;

    // ---- where redstone reaches -----------------------------------------------------------

    // the block here, or the one it rests on
    public static boolean hasSignal(Level level, BlockPos pos) {
        return level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.below());
    }

    // a curve of powered track: any of its blocks
    public static boolean hasSignal(Level level, TrackCurve curve) {
        if (!curve.electrified) return false;

        for (BlockPos filler : curve.fillers) {
            if (level.isLoaded(filler) && hasSignal(level, filler)) return true;
        }
        return false;
    }

    // a powered track: itself, or a curve that ends on it
    private static boolean isReached(Level level, TrackGraph graph, BlockPos pos) {
        if (hasSignal(level, pos)) return true;
        if (graph == null) return false;

        for (TrackCurve curve : graph.curvesEndingAt(pos)) {
            if (hasSignal(level, curve)) return true;
        }
        return false;
    }

    // ---- what is live ---------------------------------------------------------------------

    // whether a curve has power on it (the block that draws it keeps that: its lamps are lit)
    public static boolean isLive(Level level, TrackCurve curve) {
        if (!curve.electrified || !level.isLoaded(curve.anchor)) return false;

        BlockState anchor = level.getBlockState(curve.anchor);
        return anchor.getBlock() instanceof TrackFillerBlock && anchor.getValue(TrackFillerBlock.POWERED);
    }

    // Works out again which of the powered tracks along the line through `origin` are live, and
    // switches their lamps to match. For when something has changed at `origin`: the redstone
    // near it, or a track laid or taken up there (so the block there need not be a track).
    public static void refreshLine(Level level, BlockPos origin, TrackShape shape) {
        TrackGraph graph = TrackGraph.get(level);

        // Which tracks of the line redstone reaches, as far along it as could matter: a track
        // REACH from `origin` can be switched on by one REACH beyond that. (null: no powered
        // track of this line there)
        int span = 2 * REACH;
        Boolean[] reached = new Boolean[2 * span + 1];

        for (int i = -span; i <= span; i++) {
            BlockPos pos = shape.offset(origin, i);
            if (!level.isLoaded(pos)) continue;

            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PoweredTrackBlock && TrackBlock.runs(state, shape)) {
                reached[i + span] = isReached(level, graph, pos);
            }
        }

        for (int i = -REACH; i <= REACH; i++) {
            if (reached[i + span] == null) continue;

            boolean live = reached[i + span];
            for (int side = -1; side <= 1 && !live; side += 2) {
                for (int step = 1; step <= REACH; step++) {
                    Boolean there = reached[i + side * step + span];
                    if (there == null) break;   // the line of powered track ends here
                    if (there) {
                        live = true;
                        break;
                    }
                }
            }

            BlockPos pos = shape.offset(origin, i);
            BlockState state = level.getBlockState(pos);

            // (a crossing: also live if it is as part of the other line through it)
            for (TrackShape other : TrackBlock.shapes(state)) {
                if (!live && other != shape) live = isLiveAlong(level, graph, pos, other);
            }

            // Only clients are told, not the blocks around it: nothing but this class works
            // from the lamps, and it has just looked at the whole line.
            if (state.getValue(PoweredTrackBlock.POWERED) != live) {
                level.setBlock(pos, state.setValue(PoweredTrackBlock.POWERED, live), Block.UPDATE_CLIENTS);
                if (graph != null) graph.setLive(pos, live);
            }

            // a curve that ends on this track is live when the track is
            if (graph != null) {
                for (TrackCurve curve : graph.curvesEndingAt(pos)) {
                    refreshCurve(level, curve);
                }
            }
        }
    }

    // the same, for each track in the block `state`, which is or was at `origin`
    public static void refreshLines(Level level, BlockPos origin, BlockState state) {
        for (TrackShape shape : TrackBlock.shapes(state)) {
            refreshLine(level, origin, shape);
        }
    }

    // whether the powered track at `pos` is live as part of the line that runs through it this
    // way: redstone reaches it, or one of the next REACH powered tracks of that line
    private static boolean isLiveAlong(Level level, TrackGraph graph, BlockPos pos, TrackShape shape) {
        if (isReached(level, graph, pos)) return true;

        for (int side = -1; side <= 1; side += 2) {
            for (int step = 1; step <= REACH; step++) {
                BlockPos along = shape.offset(pos, side * step);
                if (!level.isLoaded(along)) break;

                BlockState state = level.getBlockState(along);
                if (!(state.getBlock() instanceof PoweredTrackBlock) || !TrackBlock.runs(state, shape)) break;
                if (isReached(level, graph, along)) return true;
            }
        }
        return false;
    }

    // works out again whether a curve is live, from the redstone at it and the tracks it joins
    private static void refreshCurve(Level level, TrackCurve curve) {
        if (!curve.electrified || !level.isLoaded(curve.anchor)) return;

        BlockState anchor = level.getBlockState(curve.anchor);
        if (!(anchor.getBlock() instanceof TrackFillerBlock)) return;

        boolean live = hasSignal(level, curve) || PoweredTrackBlock.isLive(level, curve.posA) || PoweredTrackBlock.isLive(level, curve.posB);
        if (anchor.getValue(TrackFillerBlock.POWERED) != live) {
            level.setBlock(curve.anchor, anchor.setValue(TrackFillerBlock.POWERED, live), Block.UPDATE_CLIENTS);
            TrackGraph graph = TrackGraph.get(level);
            if (graph != null) graph.setLive(curve.anchor, live);
        }
    }

    // For when the redstone at a curve may have changed, or the curve has just been laid: the
    // tracks it joins first, which it may pass power on to, then the curve itself.
    public static void curveChanged(Level level, TrackCurve curve) {
        for (BlockPos end : List.of(curve.posA, curve.posB)) {
            if (!level.isLoaded(end)) continue;

            BlockState state = level.getBlockState(end);
            if (state.getBlock() instanceof PoweredTrackBlock) {
                refreshLines(level, end, state);
            }
        }
        refreshCurve(level, curve);
    }

    // ---- when the redstone changes --------------------------------------------------------

    // for when the redstone at the block here may have changed: nothing, unless it is a
    // powered track or part of a curve of it
    public static void changedAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return;

        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof PoweredTrackBlock) {
            refreshLines(level, pos, state);
        } else if (state.getBlock() instanceof TrackFillerBlock && state.getValue(TrackFillerBlock.ELECTRIFIED)) {
            TrackGraph graph = TrackGraph.get(level);
            TrackCurve curve = (graph == null) ? null : graph.curveAt(pos);
            if (curve != null) curveChanged(level, curve);
        }
    }

    // A track is told by the game when a block next to it changes (see neighborChanged in
    // PoweredTrackBlock and TrackFillerBlock), but not when one next to the block it rests on
    // does - a redstone block set down beside the bank a track runs along, say. This is the
    // game telling everything next to a changed block: whatever rests on one of those is told
    // here.
    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        for (Direction side : event.getNotifiedSides()) {
            // (the block resting on the one below the changed block is the changed block)
            if (side != Direction.DOWN) changedAt(level, event.getPos().relative(side).above());
        }
    }
}
