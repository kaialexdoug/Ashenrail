package com.ashenlight.ashenrail;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Every piece of track in one dimension, and how the pieces join up.
//
// A straight run of track blocks is one edge. A curve is one edge. Two edges are connected
// when an end of one sits on the same spot as an end of the other - that spot is a node.
//
// A node where more than two edges meet is a junction: a curve leaves the line there, and the
// line carries on past it, or a second curve leaves the other way. Up to three ways lead on
// from a track end - to the left, straight on, and to the right - and each train goes the way
// it is steered (see TrackRoute).
//
// Tracks can also cross without being connected: two straight runs through one block (see
// TrackBlock), or a curve over other track. Neither has an end there, so there is no node, and
// a train stays on the track it is on.
//
// The graph lives on the server and is saved with the world. Clients never see it: each car
// sends the one edge it is riding (see TrainCar), and curves are drawn by a block entity.
//
// Only the chunks around the players are loaded, and track can be much longer than that. The
// graph has all of it all the time, so the blocks in chunks that are not loaded are the ones it
// remembers (see runsAt).
public class TrackGraph extends SavedData {
    private static final String DATA_NAME = "ashenrail_tracks";

    // a block that a straight run goes through, and the way the run goes: where two tracks
    // cross, two runs go through the one block
    private record Spot(BlockPos pos, TrackShape shape) {}

    private final Map<Spot, TrackEdge> edgesBySpot = new HashMap<>();
    private final Map<BlockPos, List<TrackEdge>> edgesByNode = new HashMap<>();

    private final Map<UUID, TrackCurve> curves = new HashMap<>();
    private final Map<BlockPos, UUID> curveByFiller = new HashMap<>();
    private final Map<BlockPos, List<TrackCurve>> curvesByEnd = new HashMap<>();

    public TrackGraph() {

    }

    // server only - returns null on the client
    public static TrackGraph get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        return serverLevel.getDataStorage().computeIfAbsent(TrackGraph::load, TrackGraph::new, DATA_NAME);
    }

    // ---- nodes ----------------------------------------------------------------------------

    // Track ends always sit on a half-block grid (the middle of a block edge, or a corner), so
    // doubling the coordinates gives an exact key with no rounding trouble.
    public static BlockPos nodeKey(Vec3 position) {
        return new BlockPos(
                Mth.floor(position.x * 2.0d + 0.5d),
                Mth.floor(position.y * 2.0d + 0.5d),
                Mth.floor(position.z * 2.0d + 0.5d)
        );
    }

    private void addEdge(TrackEdge edge) {
        edgesByNode.computeIfAbsent(nodeKey(edge.nodeA.position), key -> new ArrayList<>()).add(edge);
        edgesByNode.computeIfAbsent(nodeKey(edge.nodeB.position), key -> new ArrayList<>()).add(edge);
        changedAt(edge);
    }

    private void dropEdge(TrackEdge edge) {
        edge.removed = true;
        dropFromNode(nodeKey(edge.nodeA.position), edge);
        dropFromNode(nodeKey(edge.nodeB.position), edge);
        changedAt(edge);
    }

    // ---- the levers at junctions -----------------------------------------------------------
    //
    // The block of track that a junction begins at the end of has a switch lever beside it
    // (TrackBlock.LEVER), on the side the track does not branch off to. Which blocks those
    // are follows from the graph, so the graph sets the levers: whenever an edge comes or
    // goes, the two spots it ends at are looked at again a moment later (once whatever
    // changed the track has finished).

    // spots where edges have come or gone since the levers were last set (as nodeKey gives them)
    private final Set<BlockPos> changedNodes = new HashSet<>();
    // those of them in parts of the world that are not loaded: looked at again now and then
    private final Set<BlockPos> waitingNodes = new HashSet<>();

    // counts up whenever the tracks change at all (see TrackMapSync, which sends them to the
    // players' maps)
    private int revision;

    public int getRevision() {
        return this.revision;
    }

    private void changedAt(TrackEdge edge) {
        this.changedNodes.add(nodeKey(edge.nodeA.position));
        this.changedNodes.add(nodeKey(edge.nodeB.position));
        this.revision++;
    }

    // ---- the tracks as lines on a map -------------------------------------------------------

    // a curve is given as a point this often, in blocks: closer than any map shows, so that it
    // is drawn as a curve
    private static final double MAP_STEP = 0.5d;

    public boolean hasTrack() {
        return !edgesByNode.isEmpty();
    }

    // Every track as a line for a map (see TrackMapSync): {x, z, x, z, ...}, the points it
    // runs through. A straight run is its two ends, however long it is.
    public List<float[]> mapLines() {
        List<float[]> lines = new ArrayList<>();

        Set<TrackEdge> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TrackEdge edge : edgesBySpot.values()) {
            if (edge.removed || !seen.add(edge)) continue;
            lines.add(new float[]{
                    (float) edge.nodeA.position.x, (float) edge.nodeA.position.z,
                    (float) edge.nodeB.position.x, (float) edge.nodeB.position.z});
        }

        for (TrackCurve curve : curves.values()) {
            TrackEdge edge = curve.edge;
            int steps = Math.max(2, (int) Math.ceil(edge.length / MAP_STEP));
            float[] line = new float[(steps + 1) * 2];
            for (int i = 0; i <= steps; i++) {
                Vec3 at = edge.positionAt(edge.length * i / steps);
                line[i * 2] = (float) at.x;
                line[i * 2 + 1] = (float) at.z;
            }
            lines.add(line);
        }
        return lines;
    }

    // how often the spots in unloaded parts of the world are looked at again, in ticks
    private static final int WAITING_EVERY = 40;

    // called every tick (see ServerEvents)
    public void settleLevers(ServerLevel level) {
        if (!this.waitingNodes.isEmpty() && level.getGameTime() % WAITING_EVERY == 0L) {
            this.changedNodes.addAll(this.waitingNodes);
            this.waitingNodes.clear();
        }
        if (this.changedNodes.isEmpty()) return;

        List<BlockPos> nodes = new ArrayList<>(this.changedNodes);
        this.changedNodes.clear();

        for (BlockPos key : nodes) {
            if (!level.isLoaded(BlockPos.containing(key.getX() / 2.0d, key.getY() / 2.0d, key.getZ() / 2.0d))) {
                this.waitingNodes.add(key);
                continue;
            }

            // every block that track could run through to end at this spot: for each way track
            // can run, the block whose end B is here, and the block whose end A is
            for (TrackShape shape : TrackShape.values()) {
                for (int end = -1; end <= 1; end += 2) {
                    int twiceX = key.getX() - 1 - end * shape.stepX;
                    int twiceZ = key.getZ() - 1 - end * shape.stepZ;
                    if ((twiceX & 1) != 0 || (twiceZ & 1) != 0 || (key.getY() & 1) != 0) continue;

                    BlockPos pos = new BlockPos(twiceX / 2, key.getY() / 2, twiceZ / 2);
                    if (!level.isLoaded(pos)) continue;

                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof TrackBlock)) continue;

                    TrackLever lever = leverFor(pos, state.getValue(TrackBlock.SHAPE));
                    if (state.getValue(TrackBlock.LEVER) != lever) {
                        // (told to the players, and to no neighbour: nothing about the track itself changes)
                        level.setBlock(pos, state.setValue(TrackBlock.LEVER, lever), 2);
                    }
                }
            }
        }
    }

    // The lever a block of track should have. A junction begins at one of its ends when more
    // than one way leads on from there, for a train that leaves the block by that end.
    private TrackLever leverFor(BlockPos pos, TrackShape shape) {
        TrackEdge run = edgesBySpot.get(new Spot(pos, shape));
        if (run == null || run.removed) return TrackLever.NONE;

        boolean junction = false, left = false, right = false;
        for (int end = -1; end <= 1; end += 2) {
            Vec3 heading = shape.direction().scale(end);
            List<Connection> ways = ways(end > 0 ? shape.endB(pos) : shape.endA(pos), heading, run);
            if (ways.size() < 2) continue;

            junction = true;
            for (Connection way : ways) {
                // (the sides are counted for the way the block runs, not for the way this
                // train is going)
                int side = sideOf(heading, way) * end;
                if (side < 0) left = true;
                if (side > 0) right = true;
            }
        }
        if (!junction) return TrackLever.NONE;

        // it stands clear of the track that branches off: on the other side, if all of it
        // branches off to one side
        return right && !left ? TrackLever.LEFT : TrackLever.RIGHT;
    }

    private void dropFromNode(BlockPos key, TrackEdge edge) {
        List<TrackEdge> edges = edgesByNode.get(key);
        if (edges == null) return;

        edges.removeIf(other -> other == edge);
        if (edges.isEmpty()) edgesByNode.remove(key);
    }

    public boolean hasCurveAt(Vec3 position) {
        List<TrackEdge> edges = edgesByNode.get(nodeKey(position));
        if (edges == null) return false;

        for (TrackEdge edge : edges) {
            if (edge.isCurve()) return true;
        }
        return false;
    }

    // where a car ends up when it runs off one end of an edge
    public record Connection(TrackEdge edge, boolean entersAtA) {}

    // Every edge that leaves the spot `node` in (nearly) the direction `heading`: where a car
    // that arrives there going that way can carry on. A car cannot turn on the spot, so track
    // that leaves any other way does not count. `except`: the edge the car is coming off, or
    // null.
    public List<Connection> ways(Vec3 node, Vec3 heading, TrackEdge except) {
        BlockPos key = nodeKey(node);
        List<TrackEdge> candidates = edgesByNode.get(key);
        if (candidates == null) return List.of();

        List<Connection> ways = new ArrayList<>(3);
        for (TrackEdge candidate : candidates) {
            if (candidate == except || candidate.removed) continue;

            for (int end = 0; end < 2; end++) {
                boolean entersAtA = (end == 0);
                Vec3 entry = entersAtA ? candidate.nodeA.position : candidate.nodeB.position;
                if (!nodeKey(entry).equals(key)) continue;

                Vec3 outward = entersAtA ? candidate.tangentAt(0.0d) : candidate.tangentAt(candidate.length).scale(-1.0d);
                if (heading.dot(outward) > 0.7d) ways.add(new Connection(candidate, entersAtA));
            }
        }
        return ways;
    }

    // a way this close to straight on, in blocks, is straight on
    private static final double SIDE_LEAST = 0.01d;

    // How far to the left of straight on a way leads, in blocks, by the middle of it
    // (negative: to the right; 0 for track that carries straight on). `heading`: the direction
    // of travel at the spot it leaves from.
    public static double leftOf(Vec3 heading, Connection way) {
        TrackEdge edge = way.edge();
        if (!edge.isCurve()) return 0.0d;

        double along = edge.length / 2.0d;
        Vec3 from = edge.positionAt(way.entersAtA() ? 0.0d : edge.length);
        Vec3 to = edge.positionAt(way.entersAtA() ? along : edge.length - along);

        // (left of someone heading south, +z, is east, +x)
        return (to.x - from.x) * heading.z - (to.z - from.z) * heading.x;
    }

    // -1 if a way leads to the left, 1 if to the right, 0 if straight on
    public static int sideOf(Vec3 heading, Connection way) {
        double left = leftOf(heading, way);
        return left > SIDE_LEAST ? -1 : left < -SIDE_LEAST ? 1 : 0;
    }

    // Which of several ways to take. `steer`: -1 for the one that leads furthest to the left,
    // 1 for the one furthest to the right - if any leads to that side at all. If none does, and
    // when going straight on (0), it is the straightest: track that carries straight on if
    // there is some, or else the curve that leaves the line most gently.
    public static Connection choose(List<Connection> ways, Vec3 heading, int steer) {
        Connection best = null;

        if (steer != 0) {
            double furthest = SIDE_LEAST;
            for (Connection way : ways) {
                double toSide = leftOf(heading, way) * -steer;
                if (toSide > furthest) {
                    furthest = toSide;
                    best = way;
                }
            }
            if (best != null) return best;
        }

        double least = Double.MAX_VALUE;
        for (Connection way : ways) {
            double off = Math.abs(leftOf(heading, way)) + (way.edge().isCurve() ? 1.0e-6d : 0.0d);
            if (off < least) {
                least = off;
                best = way;
            }
        }
        return best;
    }

    // The edge that carries on from the A or B end of `edge`, or null at the end of the line.
    // Where several do, this is the straightest (for a train: see the next one).
    public Connection next(TrackEdge edge, boolean leavingViaB) {
        return next(edge, leavingViaB, null, false, false);
    }

    // The same, for a car of a train: where several edges carry on, it is the one that train
    // goes by (see TrackRoute). `steered`: the car is crossing in the direction the train is
    // travelling, so its driver's steering is about this junction. `remember`: the car, or a
    // bogie of it, really is crossing - it is not just being looked ahead for.
    public Connection next(TrackEdge edge, boolean leavingViaB, TrackRoute route, boolean steered, boolean remember) {
        Vec3 node = leavingViaB ? edge.nodeB.position : edge.nodeA.position;
        Vec3 heading = leavingViaB ? edge.tangentAt(edge.length) : edge.tangentAt(0.0d).scale(-1.0d);

        List<Connection> ways = ways(node, heading, edge);
        if (ways.isEmpty()) return null;
        if (route == null) return choose(ways, heading, 0);

        // (more than two edges meet here: a junction, whichever side of it this car is on)
        BlockPos key = nodeKey(node);
        boolean divides = edgesByNode.get(key).size() > 2;
        return route.pick(key, edge, !leavingViaB, heading, ways, divides, steered, remember);
    }

    // the curves that have an end at this spot
    public List<TrackCurve> curvesAt(Vec3 position) {
        List<TrackEdge> edges = edgesByNode.get(nodeKey(position));
        if (edges == null) return List.of();

        List<TrackCurve> found = new ArrayList<>();
        for (TrackEdge edge : edges) {
            TrackCurve curve = edge.isCurve() ? curves.get(edge.curveId) : null;
            if (curve != null) found.add(curve);
        }
        return found;
    }

    // ---- straight runs --------------------------------------------------------------------

    // Whether track runs this way through the block at `pos`. Where the world is not loaded there
    // is no block to look at, and it is what the graph remembers: nothing changes there.
    private boolean runsAt(Level level, BlockPos pos, TrackShape shape) {
        return level.isLoaded(pos)
                ? TrackBlock.runs(level.getBlockState(pos), shape)
                : edgesBySpot.containsKey(new Spot(pos, shape));
    }

    // true if the block `direction` steps along from `from` belongs to the same run
    private boolean isContiguous(Level level, BlockPos from, TrackShape shape, int direction) {
        BlockPos target = shape.offset(from, direction);
        if (!runsAt(level, target, shape)) return false;

        // a curve joining at the seam keeps the two sides apart as separate edges, so that all
        // three of them meet at one node instead of the curve hanging off the middle of a run
        Vec3 seam = direction > 0 ? shape.endB(from) : shape.endA(from);
        return !hasCurveAt(seam);
    }

    // (re)builds the straight edge through the track block at `pos` that runs this way
    public TrackEdge path(Level level, BlockPos pos, TrackShape shape) {
        // checking negative direction

        int negOffset = 0;
        while (isContiguous(level, shape.offset(pos, negOffset), shape, -1)) {
            negOffset--;
        }

        BlockPos startPos = shape.offset(pos, negOffset);

        // checking positive direction

        int posOffset = 0;
        while (isContiguous(level, shape.offset(pos, posOffset), shape, 1)) {
            posOffset++;
        }

        BlockPos endPos = shape.offset(pos, posOffset);
        if (level.isLoaded(pos)) this.looksAt(ChunkPos.asLong(pos));

        // whatever covered these blocks before is replaced. cars still riding an old edge
        // notice it was dropped and move themselves over to the new one.
        TrackEdge edge = TrackEdge.straight(startPos, endPos, shape);
        List<TrackEdge> replaced = new ArrayList<>(2);

        BlockPos current = startPos;
        while (true) {
            TrackEdge old = edgesBySpot.put(new Spot(current.immutable(), shape), edge);
            if (old != null && !old.removed) {
                dropEdge(old);
                replaced.add(old);
            }

            if (current.equals(endPos)) break;
            current = shape.offset(current, 1);
        }

        addEdge(edge);
        for (TrackEdge old : replaced) keepRest(level, old);
        setDirty();
        return edge;
    }

    // A straight edge has been dropped. Whatever track it ran over that has no other edge by now
    // gets one, so that no part of it is lost: the edge that took its place can be shorter.
    private void keepRest(Level level, TrackEdge dropped) {
        TrackShape shape = dropped.shape;
        int last = steps(dropped.startPos, dropped.endPos, shape);

        for (int i = 0; i <= last; i++) {
            BlockPos pos = shape.offset(dropped.startPos, i);
            Spot spot = new Spot(pos, shape);

            TrackEdge edge = edgesBySpot.get(spot);
            if (edge == null || edge.removed) {
                if (!runsAt(level, pos, shape)) {
                    edgesBySpot.remove(spot);
                    continue;
                }
                edge = path(level, pos, shape);
            }
            // (on to the end of that one)
            i = Math.max(i, steps(dropped.startPos, edge.endPos, shape));
        }
    }

    // how many blocks along a line that runs this way `to` is from `from`
    private static int steps(BlockPos from, BlockPos to, TrackShape shape) {
        return shape.stepZ != 0 ? (to.getZ() - from.getZ()) * shape.stepZ : (to.getX() - from.getX()) * shape.stepX;
    }

    // the track that ran this way through the block at `pos` is gone from it
    public void remove(Level level, BlockPos pos, TrackShape shape) {
        this.live.remove(pos.asLong());
        TrackEdge old = edgesBySpot.remove(new Spot(pos.immutable(), shape));
        if (old != null && !old.removed) dropEdge(old);

        // a curve that ended on that track has nothing left to hold on to
        removeCurvesTouching(level, pos, shape, Vec3.atCenterOf(pos));

        for (int side = -1; side <= 1; side += 2) {
            BlockPos neighbour = shape.offset(pos, side);
            if (runsAt(level, neighbour, shape)) path(level, neighbour, shape);
        }
        if (old != null) keepRest(level, old);

        setDirty();
    }

    // The straight edge through the track block at `pos` that runs this way, or null if no
    // track there does. Track that was laid before the graph knew about it (an older world, or
    // blocks set by a command) is picked up here.
    public TrackEdge edgeAt(Level level, BlockPos pos, TrackShape shape) {
        TrackEdge edge = edgesBySpot.get(new Spot(pos, shape));
        if (edge != null && !edge.removed) return edge;

        return TrackBlock.runs(level.getBlockState(pos), shape) ? path(level, pos, shape) : null;
    }

    // ---- track the graph does not know -----------------------------------------------------
    //
    // A chunk that is loaded can have track in it that is not in the graph: set by a command, or
    // lost from it (the graph used to forget the far part of a long run when the near part
    // changed). It is taken in as soon as the chunk is there, so that it is on the maps, and
    // joined up, before any train gets to it.

    // chunks that have been loaded and not been looked through yet
    private final List<LevelChunk> newChunks = new ArrayList<>();

    // (The world around it must not be looked at yet when the game tells of a chunk, or the game
    // can lock up: the chunk is looked through at the end of the tick.)
    public void chunkLoaded(LevelChunk chunk) {
        this.newChunks.add(chunk);
    }

    // called every tick (see ServerEvents)
    public void takeInNewChunks(ServerLevel level) {
        if (this.newChunks.isEmpty()) return;

        // (looking through one can load others, which are for the next tick)
        List<LevelChunk> chunks = new ArrayList<>(this.newChunks);
        this.newChunks.clear();
        for (LevelChunk chunk : chunks) takeIn(level, chunk);
    }

    private void takeIn(Level level, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            // (this only looks at which kinds of blocks there are, and rules out nearly all of them)
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof TrackBlock || state.getBlock() instanceof TrackFillerBlock)) continue;
            this.looksAt(chunk.getPos().toLong());

            BlockPos corner = new BlockPos(chunk.getPos().getMinBlockX(),
                    SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i)), chunk.getPos().getMinBlockZ());
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!(state.getBlock() instanceof TrackBlock || state.getBlock() instanceof TrackFillerBlock)) continue;

                        BlockPos pos = corner.offset(x, y, z);
                        this.setLive(pos, state.hasProperty(PoweredTrackBlock.POWERED) && state.getValue(PoweredTrackBlock.POWERED));
                        for (TrackShape shape : TrackBlock.shapes(state)) {
                            TrackEdge edge = edgesBySpot.get(new Spot(pos, shape));
                            if (edge == null || edge.removed) path(level, pos, shape);
                        }
                    }
                }
            }
        }
    }

    // The edge of the straight track that runs this way through the block at `pos`, and that of a curve, as
    // the graph has them: null if there is none. (No block is looked at, so that part of the world need not
    // be loaded.)
    public TrackEdge straightEdge(BlockPos pos, TrackShape shape) {
        TrackEdge edge = edgesBySpot.get(new Spot(pos, shape));
        return edge == null || edge.removed ? null : edge;
    }

    public TrackEdge curveEdge(UUID id) {
        TrackCurve curve = curves.get(id);
        return curve == null ? null : curve.edge;
    }

    // Every edge through the block at `pos`: the straight run of each track in it (two, where
    // tracks cross), and each curve that passes over it.
    public List<TrackEdge> edgesAt(Level level, BlockPos pos) {
        List<TrackEdge> edges = new ArrayList<>(2);

        if (level.isLoaded(pos)) {
            for (TrackShape shape : TrackBlock.shapes(level.getBlockState(pos))) {
                edges.add(edgeAt(level, pos, shape));
            }
        } else {
            for (TrackShape shape : TrackShape.values()) {
                TrackEdge edge = straightEdge(pos, shape);
                if (edge != null) edges.add(edge);
            }
        }
        for (TrackCurve curve : curvesOver(pos)) {
            edges.add(curve.edge);
        }
        return edges;
    }

    // The live edge that passes closest to `position`, if one is within reach, and that runs
    // the way `along` points there (either way round). Used by cars whose own edge was rebuilt
    // underneath them: where tracks cross, the car is to stay on its own.
    public TrackEdge edgeNear(Level level, Vec3 position, double reach, Vec3 along) {
        BlockPos centre = BlockPos.containing(position.x, position.y + 0.01d, position.z);

        TrackEdge best = null;
        double bestDistance = reach * reach;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                // (a slope can have gone up or down a little)
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos pos = centre.offset(dx, dy, dz);
                    for (TrackEdge edge : edgesAt(level, pos)) {
                        double nearest = edge.project(position);
                        if (Math.abs(edge.tangentAt(nearest).dot(along)) < 0.9d) continue;

                        double distance = edge.positionAt(nearest).distanceToSqr(position);
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = edge;
                        }
                    }
                }
            }
        }
        return best;
    }

    // the graph's own copy of an edge a car saved, or null if that track is gone
    public TrackEdge findMatching(TrackEdge saved) {
        if (saved == null) return null;

        if (saved.isCurve()) {
            TrackCurve curve = curves.get(saved.curveId);
            return curve == null ? null : curve.edge;
        }

        TrackEdge known = edgesBySpot.get(new Spot(saved.startPos, saved.shape));
        return (known != null && !known.removed && known.sameTrack(saved)) ? known : null;
    }

    // ---- curves ---------------------------------------------------------------------------

    // the curve that the filler block here is a block of
    public TrackCurve curveAt(BlockPos fillerPos) {
        UUID id = curveByFiller.get(fillerPos);
        return id == null ? null : curves.get(id);
    }

    // every curve whose rails pass over the block at `pos` - the one whose block it is, if it
    // is one's, first
    public List<TrackCurve> curvesOver(BlockPos pos) {
        List<TrackCurve> over = new ArrayList<>(1);

        TrackCurve owner = curveAt(pos);
        if (owner != null) over.add(owner);

        for (TrackCurve curve : curves.values()) {
            if (curve != owner && curve.covers(pos)) over.add(curve);
        }
        return over;
    }

    // the curves that end on the track block at `pos`
    public List<TrackCurve> curvesEndingAt(BlockPos pos) {
        return curvesByEnd.getOrDefault(pos, List.of());
    }

    private void rememberEnds(TrackCurve curve) {
        for (BlockPos end : List.of(curve.posA, curve.posB)) {
            curvesByEnd.computeIfAbsent(end, key -> new ArrayList<>()).add(curve);
        }
    }

    public Collection<TrackCurve> getCurves() {
        return Collections.unmodifiableCollection(curves.values());
    }

    public void addCurve(Level level, TrackCurve curve) {
        curves.put(curve.id, curve);
        for (BlockPos filler : curve.fillers) {
            curveByFiller.put(filler, curve.id);
        }
        rememberEnds(curve);

        addEdge(curve.edge);

        // a curve that leaves the middle of a run cuts the run in two there (see isContiguous)
        rebuildRunsAt(level, curve.posA);
        rebuildRunsAt(level, curve.posB);
        setDirty();
    }

    // Works out again the straight runs at the track block `pos`: those through it, and those
    // beyond their ends. For when a curve has come to one of its ends, which keeps the runs on
    // the two sides of that end apart, or has gone from it, which lets them merge.
    private void rebuildRunsAt(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return;

        for (TrackShape shape : TrackBlock.shapes(level.getBlockState(pos))) {
            path(level, pos, shape);

            for (int side = -1; side <= 1; side += 2) {
                BlockPos beside = shape.offset(pos, side);

                // part of the run that has just been made, or of one that still stands
                TrackEdge edge = edgesBySpot.get(new Spot(beside, shape));
                if (edge != null && !edge.removed) continue;
                if (!level.isLoaded(beside)) continue;

                if (TrackBlock.runs(level.getBlockState(beside), shape)) {
                    path(level, beside, shape);
                }
            }
        }
    }

    // ---- curves and the track they run over -------------------------------------------------
    //
    // A block is one track's only: a track block, or a block of one curve. A curve that runs
    // over other track leaves those blocks to it, and has the rest. When a track block is to
    // be laid where a block of a curve is, the curve gives the block up; and when track goes
    // from under a curve, the curve takes the bare ground - so that the ground under a curve
    // is never left open, and a curve can always be broken where it is seen to be.

    // Whether the curve that has the block here could give it up, if every block in `going`
    // went at once (a line of track being laid through it). It has to be left with one block,
    // to be drawn from.
    public boolean canRelease(BlockPos pos, Set<BlockPos> going) {
        TrackCurve curve = curveAt(pos);
        if (curve == null) return true;

        for (BlockPos filler : curve.fillers) {
            if (!going.contains(filler)) return true;
        }
        return false;
    }

    // A track block is about to be laid where a block of a curve is: the line carrying
    // straight on past the end the curve leaves, or a line that crosses the curve. The curve
    // gives the block up - it is not taken out when the block goes - and runs over the track.
    // If the block is the one the curve is drawn from, another of its blocks takes that over
    // (not one in `going`, which are about to be laid on too). False if it cannot.
    public boolean releaseFiller(Level level, BlockPos pos, Set<BlockPos> going) {
        TrackCurve curve = curveAt(pos);
        if (curve == null) return true;
        if (curve.anchor.equals(pos) && !moveAnchor(level, curve, going)) return false;

        curveByFiller.remove(pos);
        curve.fillers.remove(pos);
        setDirty();
        return true;
    }

    // has a curve drawn from another of its blocks: the one nearest its middle that is not in
    // `avoid`. False if there is none.
    private boolean moveAnchor(Level level, TrackCurve curve, Set<BlockPos> avoid) {
        BlockState drawing = level.getBlockState(curve.anchor);
        if (!(drawing.getBlock() instanceof TrackFillerBlock)) return false;

        Vec3 middle = curve.edge.positionAt(curve.edge.length / 2.0d);
        BlockPos best = null;
        for (BlockPos filler : curve.fillers) {
            if (filler.equals(curve.anchor) || avoid.contains(filler) || !level.isLoaded(filler)) continue;
            if (!(level.getBlockState(filler).getBlock() instanceof TrackFillerBlock)) continue;

            if (best == null || Vec3.atBottomCenterOf(filler).distanceToSqr(middle) < Vec3.atBottomCenterOf(best).distanceToSqr(middle)) {
                best = filler;
            }
        }
        if (best == null) return false;

        // (the block it was drawn from knows whether it is live)
        layAnchor(level, curve, best, drawing.getValue(TrackFillerBlock.POWERED));

        curve.anchor = best.immutable();
        setDirty();
        return true;
    }

    // puts down the block of a curve that it is drawn from
    void layAnchor(Level level, TrackCurve curve, BlockPos pos, boolean live) {
        BlockState anchor = curve.filler(pos).setValue(TrackFillerBlock.ANCHOR, true).setValue(TrackFillerBlock.POWERED, live);
        level.setBlock(pos, anchor, 3);
        if (level.getBlockEntity(pos) instanceof TrackCurveBlockEntity blockEntity) {
            blockEntity.setCurve(curve);
            level.sendBlockUpdated(pos, anchor, anchor, 3);
        }
    }

    // The blocks here have just lost their track. Where a curve runs over one all the same, it
    // becomes a block of that curve. Done a moment later, when whatever took the track out has
    // finished with the block.
    public void reclaimLater(Level level, List<BlockPos> spots) {
        if (!(level instanceof ServerLevel serverLevel) || curves.isEmpty()) return;

        List<BlockPos> wanted = new ArrayList<>();
        for (BlockPos pos : spots) {
            for (TrackCurve curve : curves.values()) {
                if (curve.covers(pos)) {
                    wanted.add(pos.immutable());
                    break;
                }
            }
        }
        if (wanted.isEmpty()) return;

        MinecraftServer server = serverLevel.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            for (BlockPos pos : wanted) reclaim(serverLevel, pos);
        }));
    }

    private void reclaim(Level level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced()) return;

        for (TrackCurve curve : curves.values()) {
            if (!curve.covers(pos)) continue;

            curve.fillers.add(pos);
            curveByFiller.put(pos, curve.id);
            level.setBlock(pos, curve.filler(pos), 3);
            setDirty();
            return;
        }
    }

    // lays ballast under the whole of a curve, or takes it away
    public void setBallast(Level level, TrackCurve curve, BallastKind ballast) {
        curve.ballast = ballast;
        setDirty();
        for (BlockPos filler : curve.fillers) {
            BlockState state = level.getBlockState(filler);
            if (state.getBlock() instanceof TrackFillerBlock) level.setBlock(filler, state.setValue(TrackFillerBlock.BALLAST, ballast), 3);
        }
    }

    // whether a curve leaves the track block at `pos` from an end of its track that runs this way
    private static boolean leaves(TrackCurve curve, BlockPos pos, TrackShape shape) {
        Vec3 way = shape.direction();
        return (curve.posA.equals(pos) && Math.abs(curve.edge.tangentAt(0.0d).dot(way)) > 0.99d)
                || (curve.posB.equals(pos) && Math.abs(curve.edge.tangentAt(curve.edge.length).dot(way)) > 0.99d);
    }

    // Removes every curve that ends on the track block at `pos` - or, where two tracks cross
    // there, only those that end on the one that runs the way `shape` does (null: on either).
    public void removeCurvesTouching(Level level, BlockPos pos, TrackShape shape, Vec3 dropAt) {
        for (TrackCurve curve : new ArrayList<>(curvesEndingAt(pos))) {
            if (shape == null || leaves(curve, pos, shape)) removeCurve(level, curve.id, dropAt);
        }
    }

    // Takes a curve out of the world: its edge, its filler blocks, and (if dropAt is given)
    // the track items it was built from, and its ballast.
    public void removeCurve(Level level, UUID id, Vec3 dropAt) {
        TrackCurve curve = curves.remove(id);
        if (curve == null) return;

        // forget the fillers first - clearing a filler block calls back into here
        for (BlockPos filler : curve.fillers) {
            curveByFiller.remove(filler);
        }
        for (BlockPos end : List.of(curve.posA, curve.posB)) {
            List<TrackCurve> ending = curvesByEnd.get(end);
            if (ending != null && ending.remove(curve) && ending.isEmpty()) curvesByEnd.remove(end);
        }
        dropEdge(curve.edge);

        for (BlockPos filler : curve.fillers) {
            if (level.isLoaded(filler) && level.getBlockState(filler).getBlock() instanceof TrackFillerBlock) {
                level.setBlock(filler, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // (where another curve runs over one of them, it is that curve's now)
        reclaimLater(level, new ArrayList<>(curve.fillers));

        if (dropAt != null && curve.cost > 0) {
            int remaining = curve.cost;
            while (remaining > 0) {
                int count = Math.min(remaining, 64);
                remaining -= count;
                level.addFreshEntity(new ItemEntity(level, dropAt.x, dropAt.y, dropAt.z,
                        new ItemStack(curve.item(), count)));
            }
        }
        if (dropAt != null && curve.ballast != BallastKind.NONE) {
            TrackBallast.giveBack(level, BlockPos.containing(dropAt), curve.ballast, curve.blockLength());
        }

        // the runs it joined were kept apart at its ends (see isContiguous); let them merge again
        for (BlockPos end : List.of(curve.posA, curve.posB)) {
            if (!level.isLoaded(end)) continue;

            BlockState endState = level.getBlockState(end);
            rebuildRunsAt(level, end);
            // (and a powered track may have had its power from the curve)
            if (endState.getBlock() instanceof PoweredTrackBlock) {
                TrackPower.refreshLines(level, end, endState);
            }
        }

        setDirty();
    }

    // ---- power ----------------------------------------------------------------------------
    //
    // The blocks themselves know whether they have power (see TrackPower). Where they are not loaded, it
    // is as it was when they last were: nothing changes there.

    // the blocks with power on them, and the chunks that were ever looked through for them
    private final LongSet live = new LongOpenHashSet(), lookedAt = new LongOpenHashSet();

    void setLive(BlockPos pos, boolean on) {
        if (on ? this.live.add(pos.asLong()) : this.live.remove(pos.asLong())) setDirty();
    }

    private void looksAt(long chunk) {
        if (this.lookedAt.add(chunk)) setDirty();
    }

    // (in an older world, track that nobody has come near since is taken to have power)
    private boolean wasLive(BlockPos pos) {
        return this.live.contains(pos.asLong()) || !this.lookedAt.contains(ChunkPos.asLong(pos));
    }

    // whether the track at this spot of an edge is powered track with power on it
    public boolean isLiveAt(Level level, TrackEdge edge, double distance) {
        if (edge == null) return false;

        if (edge.isCurve()) {
            TrackCurve curve = curves.get(edge.curveId);
            if (curve == null) return false;
            return level.isLoaded(curve.anchor) ? TrackPower.isLive(level, curve) : curve.electrified && wasLive(curve.anchor);
        }

        // a straight run: which of its blocks the spot is on
        double blockLength = edge.shape.isDiagonal() ? Math.sqrt(2.0d) : 1.0d;
        int last = (int) Math.round(edge.length / blockLength) - 1;
        int index = Mth.clamp(Mth.floor(distance / blockLength), 0, Math.max(0, last));
        BlockPos pos = edge.shape.offset(edge.startPos, index);
        return level.isLoaded(pos) ? PoweredTrackBlock.isLive(level, pos) : wasLive(pos);
    }

    // ---- saving ---------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag edgeList = new ListTag();
        Set<TrackEdge> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (TrackEdge edge : edgesBySpot.values()) {
            if (!edge.removed && seen.add(edge)) {
                edgeList.add(edge.toTag());
            }
        }
        tag.put("Edges", edgeList);

        ListTag curveList = new ListTag();
        for (TrackCurve curve : curves.values()) {
            curveList.add(curve.toTag());
        }
        tag.put("Curves", curveList);
        tag.putLongArray("Live", this.live.toLongArray());
        tag.putLongArray("LookedAt", this.lookedAt.toLongArray());

        return tag;
    }

    public static TrackGraph load(CompoundTag tag) {
        TrackGraph graph = new TrackGraph();

        ListTag edgeList = tag.getList("Edges", Tag.TAG_COMPOUND);
        for (int i = 0; i < edgeList.size(); i++) {
            TrackEdge edge = TrackEdge.fromTag(edgeList.getCompound(i));
            if (edge == null || edge.isCurve()) continue;

            BlockPos current = edge.startPos;
            for (int guard = 0; guard < 100000; guard++) {
                graph.edgesBySpot.put(new Spot(current.immutable(), edge.shape), edge);
                if (current.equals(edge.endPos)) break;
                current = edge.shape.offset(current, 1);
            }
            graph.addEdge(edge);
        }

        ListTag curveList = tag.getList("Curves", Tag.TAG_COMPOUND);
        for (int i = 0; i < curveList.size(); i++) {
            TrackCurve curve = TrackCurve.fromTag(curveList.getCompound(i));
            if (curve == null) continue;

            graph.curves.put(curve.id, curve);
            for (BlockPos filler : curve.fillers) {
                graph.curveByFiller.put(filler, curve.id);
            }
            graph.rememberEnds(curve);
            graph.addEdge(curve.edge);
        }

        for (long pos : tag.getLongArray("Live")) graph.live.add(pos);
        for (long chunk : tag.getLongArray("LookedAt")) graph.lookedAt.add(chunk);

        // Only the junctions are looked at after loading: a world from before there were
        // levers gets its levers, and nothing else is touched.
        graph.changedNodes.clear();
        for (Map.Entry<BlockPos, List<TrackEdge>> node : graph.edgesByNode.entrySet()) {
            if (node.getValue().size() > 2) graph.changedNodes.add(node.getKey());
        }

        return graph;
    }
}
