package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.ashenlight.ashenrail.TrackBlock.SHAPE;

// Joins two track blocks. If their ends point straight at each other the gap is filled with
// track blocks; otherwise a curve is laid between them. What is laid is the kind of track the
// player is holding - plain or powered - whatever the two tracks it joins are.
//
// Junctions are made the same way. The end a link leaves need not be free: a curve can leave
// an end that the line carries on from, or that a curve leaves already, and the line can be
// laid on past an end that curves leave. Up to three ways can lead on from one end of a track
// - one to the left, one straight on and one to the right (see TrackGraph) - and where they
// leave it together they share the ground: a curve runs over the first few blocks of the line
// it branches from.
//
// Tracks at different heights are joined with a slope: a curve that climbs, whether it bends as well
// or runs straight. It has to be long enough not to be too steep, and it cannot bend both ways.
//
// A link can also run across track that is in its way, without joining it: that is a crossing.
// A line of track blocks laid through a track block is laid across it, in the same block (see
// TrackBlock); laid through a curve, it takes the curve's blocks there, and the curve runs
// over it. A curve runs over whatever track is on the ground already.
public final class TrackLinker {
    private static final int MAX_STRAIGHT_BLOCKS = 128;
    // how many ways can lead on from one end of a track
    private static final int MAX_WAYS = 3;

    private TrackLinker() {}

    // Track that lies higher or lower than this over the ground of a block, compared to other track there,
    // does not cross that: it is in its way. In steps (see TrackFillerBlock), a quarter of a block.
    private static final int MOST_APART = 2;

    // reason: the last word of the message's key ("linked_curve", "too_tight", "already", ...)
    // laid: the track blocks that were laid, or one block of the curve
    public record Result(boolean success, String reason, Component message, List<BlockPos> laid) {}

    // Where the track of a link would run, for showing it before it is laid: points along it,
    // half a block apart, whether it could be laid as things stand, and whether it is a straight
    // line of plain track blocks (if not, it is a curve).
    public record Preview(List<Vec3> path, boolean possible, boolean straight) {}

    private static final double PREVIEW_STEP = 0.5d;

    // an end of a track block, and the way out of the block there. goesOn: the line carries on
    // from it. free: nothing is attached to it - it does not, and no curve leaves it either.
    private record End(Vec3 point, Vec3 outward, boolean goesOn, boolean free) {}

    // The two ends a link would join, and whether plain track blocks in a line do it. Where
    // two tracks cross in a block, the end is of one of them: shapeA and shapeB are the ways
    // the two tracks that are joined run.
    private record Join(End a, End b, TrackShape shapeA, TrackShape shapeB, boolean straight) {}

    private static Result fail(String key, Object... args) {
        return new Result(false, key, Component.translatable("message.ashenrail.track." + key, args), List.of());
    }

    // whether the block here has track in it that runs this way
    private static boolean isTrack(Level level, BlockPos pos, TrackShape shape) {
        return TrackBlock.runs(level.getBlockState(pos), shape);
    }

    // whether there is track of any kind on the ground here: a track block, or a block of a curve
    private static boolean hasTrack(Level level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        return block instanceof TrackBlock || block instanceof TrackFillerBlock;
    }

    // the two ends of the track block at `pos` (which need not have been placed yet)
    private static List<End> ends(Level level, TrackGraph graph, BlockPos pos, TrackShape shape) {
        List<End> ends = new ArrayList<>();

        for (int side = -1; side <= 1; side += 2) {
            Vec3 point = side > 0 ? shape.endB(pos) : shape.endA(pos);
            boolean goesOn = isTrack(level, shape.offset(pos, side), shape);
            ends.add(new End(point, shape.direction().scale(side), goesOn, !goesOn && !graph.hasCurveAt(point)));
        }
        return ends;
    }

    // What stops a curve from being one more way out of the ends it would join, or null. `edge`:
    // the curve, running from the first end to the second.
    private static Result junctionProblem(TrackGraph graph, TrackEdge edge, Join join) {
        for (int i = 0; i < 2; i++) {
            End end = (i == 0) ? join.a() : join.b();
            if (end.free()) continue;

            // (the line carrying straight on is not counted here: it never is in a curve's way)
            List<TrackGraph.Connection> ways = graph.ways(end.point(), end.outward(), null);
            if (ways.size() >= MAX_WAYS) return fail("junction_full");

            int side = TrackGraph.sideOf(end.outward(), new TrackGraph.Connection(edge, i == 0));
            // (a slope can lead straight on: not where the line does already)
            if (side == 0 && end.goesOn()) return fail("junction_side");
            for (TrackGraph.Connection way : ways) {
                if (TrackGraph.sideOf(end.outward(), way) == side) return fail("junction_side");
            }
        }
        return null;
    }

    // whether a slope leads straight on from this end, where a line would
    private static boolean leadsStraightOn(TrackGraph graph, End end) {
        for (TrackGraph.Connection way : graph.ways(end.point(), end.outward(), null)) {
            if (way.edge().isCurve() && TrackGraph.sideOf(end.outward(), way) == 0) return true;
        }
        return false;
    }

    // The lowest layer (1, 2, 3...) that no curve a new curve runs over is drawn on: those at
    // either of its ends, and those it crosses. Two curves that leave the same end run over
    // each other at first, and curves that cross do where they cross: drawn at exactly the same
    // height, the two would flicker through each other (see TrackCurveModel). `edge`: the
    // new curve.
    private static int freeLayer(TrackGraph graph, Join join, TrackEdge edge) {
        Set<Integer> used = new HashSet<>();
        for (TrackCurve curve : graph.curvesAt(join.a().point())) used.add(curve.layer);
        for (TrackCurve curve : graph.curvesAt(join.b().point())) used.add(curve.layer);
        for (BlockPos pos : TrackCurve.blocksAlong(edge).keySet()) {
            for (TrackCurve curve : graph.curvesOver(pos)) used.add(curve.layer);
        }

        int layer = 1;
        while (used.contains(layer)) layer++;
        return layer;
    }

    private static int countTrackItems(Player player, Item track) {
        Inventory inventory = player.getInventory();

        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(track)) count += stack.getCount();
        }
        return count;
    }

    private static void takeTrackItems(Player player, Item track, int amount) {
        Inventory inventory = player.getInventory();

        for (int slot = 0; slot < inventory.getContainerSize() && amount > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(track)) continue;

            int taken = Math.min(amount, stack.getCount());
            stack.shrink(taken);
            amount -= taken;
        }
    }

    // Server side only. `with`: the track item the player is linking with, which is what the
    // link is made of and paid for in.
    public static Result link(Level level, Player player, BlockPos from, BlockPos to, TrackItem with) {
        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return fail("missing");

        BlockState stateA = level.getBlockState(from);
        BlockState stateB = level.getBlockState(to);
        if (!(stateA.getBlock() instanceof TrackBlock) || !(stateB.getBlock() instanceof TrackBlock)) {
            return fail("missing");
        }

        boolean[] sameRun = new boolean[1];
        Join join = join(level, graph, from, to, null, sameRun);
        if (join == null) return fail(sameRun[0] ? "already" : "no_end");

        return join.straight()
                ? fillStraight(level, graph, player, from, to, join, with)
                : layCurve(level, graph, player, from, to, join, with);
    }

    // What joining the selected track to another would lay, without laying it. `placing` is the
    // shape of a track block that is not there yet and would be put at `to`; null if `to` is a
    // track already. Null if there is nothing to show (no track, or no ends that could meet).
    public static Preview preview(Level level, BlockPos from, BlockPos to, TrackShape placing) {
        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return null;

        if (!(level.getBlockState(from).getBlock() instanceof TrackBlock)) return null;
        if (placing == null && !(level.getBlockState(to).getBlock() instanceof TrackBlock)) return null;

        Join join = join(level, graph, from, to, placing, new boolean[1]);
        if (join == null) return null;

        List<Vec3> path = new ArrayList<>();

        if (join.straight()) {
            List<BlockPos> gap = straightGap(level, from, to, join.shapeA(), join.a());
            Vec3 start = join.a().point();
            Vec3 along = join.b().point().subtract(start);
            double length = along.length();
            if (length > 2.0d * MAX_STRAIGHT_BLOCKS) return null;

            for (double d = 0.0d; d <= length; d += PREVIEW_STEP) {
                path.add(start.add(along.scale(d / length)));
            }
            return new Preview(path, lineProblem(level, graph, gap, join) == null, true);
        }

        Vec3[] control = TrackCurve.controlPoints(join.a().point(), join.a().outward(), join.b().point(), join.b().outward());
        TrackEdge edge = TrackEdge.curve(UUID.randomUUID(), control);
        if (edge.length > 2.0d * TrackCurve.MAX_LENGTH) return null;

        for (double d = 0.0d; d <= edge.length; d += PREVIEW_STEP) {
            path.add(edge.positionAt(d));
        }
        List<BlockPos> fillers = curveFillers(level, edge, from, to);
        return new Preview(path, curveProblem(level, graph, control, edge, fillers, join) == null, false);
    }

    // The ends a link between the tracks at `from` and `to` would join, or null if none could
    // be. `placing`: the way a track block that is not there yet would run at `to`, or null if
    // there is track at `to`. `sameRun` is set if the two are blocks of one run of track.
    private static Join join(Level level, TrackGraph graph, BlockPos from, BlockPos to, TrackShape placing, boolean[] sameRun) {
        // The pair of ends that point toward each other. Ends that sit exactly side by side
        // count too: joining those is a U-turn. Two free ends come before any others, so that
        // the end of a line is joined on from, not branched off behind; after that, the pair
        // that is closest together. Where two tracks cross in a block, the ends of both are
        // tried.
        End endA = null;
        End endB = null;
        TrackShape shapeA = null;
        TrackShape shapeB = null;
        boolean bothFree = false;
        double closest = Double.MAX_VALUE;

        List<TrackShape> shapesB = (placing != null) ? List.of(placing) : TrackBlock.shapes(level.getBlockState(to));

        for (TrackShape wayA : TrackBlock.shapes(level.getBlockState(from))) {
            for (TrackShape wayB : shapesB) {
                // (two blocks of one run have nothing to join)
                if (placing == null && graph.edgeAt(level, from, wayA) == graph.edgeAt(level, to, wayB)) {
                    sameRun[0] = true;
                    continue;
                }

                for (End a : ends(level, graph, from, wayA)) {
                    for (End b : ends(level, graph, to, wayB)) {
                        Vec3 gap = b.point().subtract(a.point());
                        double distance = gap.lengthSqr();

                        boolean facing = distance > 1.0e-6d && a.outward().dot(gap) > -1.0e-6d && b.outward().dot(gap) < 1.0e-6d;
                        if (!facing) continue;

                        boolean free = a.free() && b.free();
                        if (endA == null || (free && !bothFree) || (free == bothFree && distance < closest)) {
                            closest = distance;
                            bothFree = free;
                            endA = a;
                            endB = b;
                            shapeA = wayA;
                            shapeB = wayB;
                        }
                    }
                }
            }
        }
        if (endA == null) return null;

        Vec3 towardB = endB.point().subtract(endA.point()).normalize();
        boolean inLine = shapeA == shapeB
                && endA.outward().dot(endB.outward()) < -0.9999d
                && endA.outward().dot(towardB) > 0.9999d;

        return new Join(endA, endB, shapeA, shapeB, inLine);
    }

    // the first of these blocks that something is in the way at, or null
    private static BlockPos blockedAt(Level level, List<BlockPos> blocks) {
        for (BlockPos pos : blocks) {
            if (!level.getBlockState(pos).canBeReplaced()) return pos;
        }
        return null;
    }

    // The same for a line of track blocks running the way `shape` does, which can also be laid
    // through other track: across a track block that has one track in it, and where the blocks
    // of a curve are, as long as the curve is left with a block to be drawn from.
    private static BlockPos blockedAt(Level level, TrackGraph graph, List<BlockPos> blocks, TrackShape shape) {
        Set<BlockPos> going = new HashSet<>(blocks);

        for (BlockPos pos : blocks) {
            BlockState state = level.getBlockState(pos);
            if (state.canBeReplaced()) continue;

            boolean crossing = TrackBlock.crossed(state, shape, null) != null;
            boolean overCurve = state.getBlock() instanceof TrackFillerBlock && TrackFillerBlock.heightOf(state) <= MOST_APART
                    && graph.canRelease(pos, going);
            if (!crossing && !overCurve) return pos;
        }
        return null;
    }

    // The blocks between two tracks in a line that have no track of that line yet, or null if
    // the two are too far apart.
    private static List<BlockPos> straightGap(Level level, BlockPos from, BlockPos to, TrackShape shape, End endA) {
        int direction = endA.outward().dot(shape.direction()) > 0.0d ? 1 : -1;

        List<BlockPos> gap = new ArrayList<>();
        BlockPos current = shape.offset(from, direction);
        for (int steps = 0; !current.equals(to); steps++) {
            if (steps >= MAX_STRAIGHT_BLOCKS) return null;
            if (!isTrack(level, current, shape)) gap.add(current);
            current = shape.offset(current, direction);
        }
        return gap;
    }

    // what stops a line from being laid in this gap (see straightGap), or null if nothing does
    private static Result lineProblem(Level level, TrackGraph graph, List<BlockPos> gap, Join join) {
        if (gap == null) return fail("too_far");
        if (gap.isEmpty()) return fail("already");
        if (leadsStraightOn(graph, join.a()) || leadsStraightOn(graph, join.b())) return fail("junction_side");

        BlockPos blocked = blockedAt(level, graph, gap, join.shapeA());
        return blocked == null ? null : fail("blocked", blocked.getX(), blocked.getY(), blocked.getZ());
    }

    private static Result fillStraight(Level level, TrackGraph graph, Player player, BlockPos from, BlockPos to, Join join, TrackItem with) {
        TrackShape shape = join.shapeA();

        List<BlockPos> gap = straightGap(level, from, to, shape, join.a());
        Result problem = lineProblem(level, graph, gap, join);
        if (problem != null) return problem;

        if (!player.isCreative()) {
            if (countTrackItems(player, with) < gap.size()) return fail("not_enough", gap.size());
            takeTrackItems(player, with, gap.size());
        }

        BlockState track = with.getBlock().defaultBlockState().setValue(SHAPE, shape);
        Set<BlockPos> going = new HashSet<>(gap);
        for (BlockPos pos : gap) {
            // a track that is in the way is crossed: the new one is laid across it, in its block
            BlockState crossed = TrackBlock.crossed(level.getBlockState(pos), shape, with.getBlock());
            if (crossed != null) {
                level.setBlock(pos, crossed, 3);
                continue;
            }

            // (a curve that the line runs through gives the block up, and stays, over the line)
            graph.releaseFiller(level, pos, going);
            level.setBlock(pos, track, 3);
        }

        level.playSound(null, to, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
        return new Result(true, "linked_straight", Component.translatable("message.ashenrail.track.linked_straight", gap.size()), gap);
    }

    // The blocks a curve passes over that would be its own: not the two tracks it joins, and
    // not where track is on the ground already - the line it branches from at a junction, a
    // curve that leaves the same end, or track that it crosses. It runs over those.
    private static List<BlockPos> curveFillers(Level level, TrackEdge edge, BlockPos from, BlockPos to) {
        List<BlockPos> fillers = new ArrayList<>(TrackCurve.blocksAlong(edge).keySet());
        fillers.remove(from);
        fillers.remove(to);
        fillers.removeIf(pos -> hasTrack(level, pos));
        return fillers;
    }

    // what stops this curve from being laid, or null if nothing does
    private static Result curveProblem(Level level, TrackGraph graph, Vec3[] control, TrackEdge edge, List<BlockPos> fillers, Join join) {
        // a little slack, because a bezier is only very nearly a circle: a quarter turn laid out
        // with a radius of exactly MIN_RADIUS measures a hair under it in places
        if (TrackCurve.tightestRadius(control) < TrackCurve.MIN_RADIUS - 0.1d) return fail("too_tight");
        double grade = TrackCurve.steepest(control);
        if (grade > 0.0d && TrackCurve.isSBend(control)) return fail("s_slope");
        if (grade > TrackCurve.MAX_GRADE) return fail("too_steep");
        if (edge.length > TrackCurve.MAX_LENGTH) return fail("too_far");

        Result junction = junctionProblem(graph, edge, join);
        if (junction != null) return junction;

        if (fillers.isEmpty()) return fail("too_close");

        BlockPos blocked = blockedAt(level, fillers);
        for (Map.Entry<BlockPos, Integer> block : TrackCurve.blocksAlong(edge).entrySet()) {
            // (it can run over other track, but only at the height of that)
            if (blocked == null && hasTrack(level, block.getKey())
                    && Math.abs(TrackFillerBlock.heightOf(level.getBlockState(block.getKey())) - block.getValue()) > MOST_APART) blocked = block.getKey();
        }
        if (blocked != null) return fail("blocked", blocked.getX(), blocked.getY(), blocked.getZ());
        return null;
    }

    private static Result layCurve(Level level, TrackGraph graph, Player player, BlockPos from, BlockPos to, Join join, TrackItem with) {
        End endA = join.a();
        End endB = join.b();
        Vec3[] control = TrackCurve.controlPoints(endA.point(), endA.outward(), endB.point(), endB.outward());

        UUID id = UUID.randomUUID();
        TrackEdge edge = TrackEdge.curve(id, control);
        List<BlockPos> fillers = curveFillers(level, edge, from, to);

        Result problem = curveProblem(level, graph, control, edge, fillers, join);
        if (problem != null) return problem;

        int cost = TrackCurve.blockLength(edge);
        if (!player.isCreative()) {
            if (countTrackItems(player, with) < cost) return fail("not_enough", cost);
            takeTrackItems(player, with, cost);
        }

        // the anchor is the filler nearest the middle, which keeps the whole curve inside the
        // distance its block entity is drawn from
        Vec3 middle = edge.positionAt(edge.length / 2.0d);
        BlockPos anchor = fillers.get(0);
        for (BlockPos pos : fillers) {
            if (Vec3.atBottomCenterOf(pos).distanceToSqr(middle) < Vec3.atBottomCenterOf(anchor).distanceToSqr(middle)) {
                anchor = pos;
            }
        }

        // the graph has to know the curve before its blocks appear, so that they can find it
        // (the curve is of the track it is laid with: its sleepers, and its third rail if that
        // is powered track)
        TrackMaterial material = ((TrackBlock) with.getBlock()).material;
        boolean electrified = with.getBlock() instanceof PoweredTrackBlock;
        TrackCurve curve = new TrackCurve(id, from, to, control, fillers, anchor, cost, material, electrified, freeLayer(graph, join, edge));
        graph.addCurve(level, curve);

        for (BlockPos pos : fillers) {
            if (!pos.equals(anchor)) level.setBlock(pos, curve.filler(pos), 3);
        }
        graph.layAnchor(level, curve, anchor, false);

        // it may be laid where redstone already reaches it, or onto a live track
        TrackPower.curveChanged(level, curve);

        level.playSound(null, to, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
        return new Result(true, "linked_curve", Component.translatable("message.ashenrail.track.linked_curve"), List.of(anchor));
    }
}
