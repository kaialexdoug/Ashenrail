package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// A curved piece of track joining the free ends of two track blocks.
//
// It is not made of track blocks. The curve itself is just four bezier control points; in the
// world it is stood in for by filler blocks (so it can be seen, walked on and broken), one
// of which - the anchor - carries the block entity that tells clients its shape.
//
// A curve can climb as well, if its two ends are not at the same height: a slope is a curve too, even
// if it runs straight. It leaves both ends level.
//
// A curve can run over other track: the line it branches from at a junction, or track it
// crosses. The blocks it has in common with that are not its own (a block is one track's
// only); it has the others. See TrackGraph for how a block changes hands when track goes.
public class TrackCurve {
    // Tighter than this and the cars visibly swing off the rails.
    public static final double MIN_RADIUS = 3.5d;
    public static final double MAX_LENGTH = 48.0d;
    // the most a slope climbs where it is steepest: one block in five
    public static final double MAX_GRADE = 0.2d;
    // how gently a straight slope begins and ends, where it is long enough: as the radius of that bend
    private static final double EASE_RADIUS = 16.0d;

    public final UUID id;

    // the track blocks whose ends this curve joins
    public final BlockPos posA;
    public final BlockPos posB;

    public final List<BlockPos> fillers;
    // (another of its blocks takes over when a track is laid where this one is)
    public BlockPos anchor;

    // how many track items went into it, handed back when it is broken
    public final int cost;

    // the track it was laid with: what its sleepers are made of, and whether it is powered
    // track, with the third rail (see TrackPower for when it is live)
    public final TrackMaterial material;
    public final boolean electrified;

    // Which layer it is drawn on: 1, or a higher one if a curve that leaves the same track end,
    // or one that it crosses, has that already. A layer is a hair's height, there so that track
    // running over track does not flicker (see TrackCurveModel).
    public final int layer;

    // the ballast it lies on, if it does (see TrackBallast, and TrackGraph.setBallast)
    public BallastKind ballast = BallastKind.NONE;

    public final TrackEdge edge;

    // every block its rails pass over, its own or not, and how high it lies in each: worked out when
    // first asked for
    private Map<BlockPos, Integer> covered = null;

    public TrackCurve(UUID id, BlockPos posA, BlockPos posB, Vec3[] control, List<BlockPos> fillers, BlockPos anchor, int cost, TrackMaterial material, boolean electrified, int layer) {
        this.id = id;
        this.posA = posA.immutable();
        this.posB = posB.immutable();
        this.fillers = new ArrayList<>(fillers);
        this.anchor = anchor.immutable();
        this.cost = cost;
        this.material = material;
        this.electrified = electrified;
        this.layer = layer;
        this.edge = TrackEdge.curve(id, control);
    }

    // the track item it is made of
    public Item item() {
        return AshenRail.trackItem(this.material, this.electrified);
    }

    private Map<BlockPos, Integer> covered() {
        if (this.covered == null) this.covered = blocksAlong(this.edge);
        return this.covered;
    }

    // whether its rails pass over this block
    public boolean covers(BlockPos pos) {
        return this.covered().containsKey(pos);
    }

    // how many blocks of track, or of ballast, it takes
    public int blockLength() {
        return blockLength(this.edge);
    }

    public static int blockLength(TrackEdge edge) {
        return Math.max(1, (int) Math.round(edge.length));
    }

    // the block that stands in for it here
    public BlockState filler(BlockPos pos) {
        return AshenRail.TRACK_FILLER.get().defaultBlockState()
                .setValue(TrackFillerBlock.HEIGHT, this.covered().getOrDefault(pos, 0))
                .setValue(TrackFillerBlock.BALLAST, this.ballast);
    }

    // ---- geometry -------------------------------------------------------------------------

    // The curve leaves each end heading straight out of its track block (outA / outB are unit
    // vectors pointing away from the block), so it always meets the track without a kink.
    //
    // The handle length is the one that turns the bezier into a near-perfect circular arc when
    // the two ends are placed symmetrically; anything else still comes out smooth.
    public static Vec3[] controlPoints(Vec3 endA, Vec3 outA, Vec3 endB, Vec3 outB) {
        double chord = Math.hypot(endB.x - endA.x, endB.z - endA.z);

        // how far the track turns between the two ends: 0 for an S-bend, 90 for a corner
        double turn = Math.acos(Mth.clamp(outA.dot(outB.scale(-1.0d)), -1.0d, 1.0d));
        double quarter = Math.cos(turn / 4.0d);
        double handle = chord / (3.0d * quarter * quarter);

        // A slope that runs straight is made steady: it climbs evenly for most of its length, and only
        // as much of each end is bent as it takes to do that gently.
        double climb = Math.abs(endB.y - endA.y);
        if (climb > 0.0d && turn < 1.0e-3d) handle = Math.min(handle, Math.sqrt(EASE_RADIUS * climb * 2.0d / 3.0d));

        return new Vec3[]{
                endA,
                endA.add(outA.scale(handle)),
                endB.add(outB.scale(handle)),
                endB
        };
    }

    // the smallest radius anywhere along the curve (very large for a nearly straight one)
    public static double tightestRadius(Vec3[] control) {
        double tightest = Double.MAX_VALUE;

        for (int i = 0; i <= 64; i++) {
            double t = i / 64.0d;
            double u = 1.0d - t;

            // first and second derivative of the bezier, flattened onto the ground
            double dx = 3.0d * u * u * (control[1].x - control[0].x) + 6.0d * u * t * (control[2].x - control[1].x) + 3.0d * t * t * (control[3].x - control[2].x);
            double dz = 3.0d * u * u * (control[1].z - control[0].z) + 6.0d * u * t * (control[2].z - control[1].z) + 3.0d * t * t * (control[3].z - control[2].z);
            double ddx = 6.0d * u * (control[2].x - 2.0d * control[1].x + control[0].x) + 6.0d * t * (control[3].x - 2.0d * control[2].x + control[1].x);
            double ddz = 6.0d * u * (control[2].z - 2.0d * control[1].z + control[0].z) + 6.0d * t * (control[3].z - 2.0d * control[2].z + control[1].z);

            double speed = Math.sqrt(dx * dx + dz * dz);
            double cross = Math.abs(dx * ddz - dz * ddx);
            if (speed < 1.0e-6d) return 0.0d;
            if (cross > 1.0e-9d) {
                tightest = Math.min(tightest, speed * speed * speed / cross);
            }
        }
        return tightest;
    }

    // how steep a curve is where it is steepest: how far it climbs there for each block along the ground
    public static double steepest(Vec3[] control) {
        double steepest = 0.0d;
        for (int i = 0; i <= 64; i++) {
            double t = i / 64.0d, u = 1.0d - t;
            Vec3 along = control[1].subtract(control[0]).scale(u * u)
                    .add(control[2].subtract(control[1]).scale(2.0d * u * t))
                    .add(control[3].subtract(control[2]).scale(t * t));
            steepest = Math.max(steepest, Math.abs(along.y) / Math.max(1.0e-9d, along.horizontalDistance()));
        }
        return steepest;
    }

    // whether a curve bends one way first and then the other
    public static boolean isSBend(Vec3[] control) {
        Vec3 across = control[3].subtract(control[0]), from = control[1].subtract(control[0]), to = control[3].subtract(control[2]);
        // (to which side of the straight line between its ends it sets out, and arrives)
        double leaves = across.x * from.z - across.z * from.x, arrives = across.x * to.z - across.z * to.x;
        return leaves * arrives > 1.0e-6d;
    }

    // Every block the rails pass over, in order along the curve, and how high the track lies in it (see
    // TrackFillerBlock). The track is about a block wide, so each sample also claims the blocks under
    // its left and right rail.
    public static Map<BlockPos, Integer> blocksAlong(TrackEdge edge) {
        // (for each column of blocks: the heights it has there, added up, and how many they are)
        Map<BlockPos, double[]> columns = new LinkedHashMap<>();

        int steps = Math.max(1, (int) Math.ceil(edge.length * 8.0d));
        for (int i = 0; i <= steps; i++) {
            double distance = edge.length * i / steps;
            Vec3 centre = edge.positionAt(distance);
            Vec3 tangent = edge.tangentAt(distance);

            for (double side = -0.45d; side <= 0.451d; side += 0.45d) {
                double x = centre.x + tangent.z * side;
                double z = centre.z - tangent.x * side;
                double[] heights = columns.computeIfAbsent(new BlockPos(Mth.floor(x), 0, Mth.floor(z)), column -> new double[2]);
                heights[0] += centre.y;
                heights[1]++;
            }
        }

        Map<BlockPos, Integer> blocks = new LinkedHashMap<>();
        columns.forEach((column, heights) -> {
            int height = (int) Math.round(heights[0] / heights[1] * TrackFillerBlock.STEPS);
            blocks.put(column.atY(Math.floorDiv(height, TrackFillerBlock.STEPS)), Math.floorMod(height, TrackFillerBlock.STEPS));
        });
        return blocks;
    }

    // ---- saving ---------------------------------------------------------------------------

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", this.id);
        tag.put("PosA", NbtUtils.writeBlockPos(this.posA));
        tag.put("PosB", NbtUtils.writeBlockPos(this.posB));
        tag.put("Points", TrackEdge.writePoints(this.edge.control));
        tag.put("Anchor", NbtUtils.writeBlockPos(this.anchor));
        tag.putInt("Cost", this.cost);
        tag.putString("Material", this.material.getSerializedName());
        tag.putBoolean("Electrified", this.electrified);
        tag.putInt("Layer", this.layer);
        tag.putString("Ballast", this.ballast.getSerializedName());

        ListTag fillerList = new ListTag();
        for (BlockPos filler : this.fillers) {
            fillerList.add(NbtUtils.writeBlockPos(filler));
        }
        tag.put("Fillers", fillerList);
        return tag;
    }

    public static TrackCurve fromTag(CompoundTag tag) {
        Vec3[] points = TrackEdge.readPoints(tag.getList("Points", Tag.TAG_DOUBLE));
        if (points == null || !tag.hasUUID("Id")) return null;

        List<BlockPos> fillers = new ArrayList<>();
        ListTag fillerList = tag.getList("Fillers", Tag.TAG_COMPOUND);
        for (int i = 0; i < fillerList.size(); i++) {
            fillers.add(NbtUtils.readBlockPos(fillerList.getCompound(i)));
        }

        TrackCurve curve = new TrackCurve(
                tag.getUUID("Id"),
                NbtUtils.readBlockPos(tag.getCompound("PosA")),
                NbtUtils.readBlockPos(tag.getCompound("PosB")),
                points,
                fillers,
                NbtUtils.readBlockPos(tag.getCompound("Anchor")),
                tag.getInt("Cost"),
                TrackMaterial.byName(tag.getString("Material")),
                tag.getBoolean("Electrified"),
                // (a curve from before there were layers is on the first)
                Math.max(1, tag.getInt("Layer"))
        );
        // (when there was one kind, it was only saved whether there is any)
        curve.ballast = tag.contains("Ballast", Tag.TAG_STRING) ? BallastKind.byName(tag.getString("Ballast"))
                : tag.getBoolean("Ballast") ? BallastKind.STONE : BallastKind.NONE;
        return curve;
    }
}
