package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

// Sits in the anchor filler block of a curve and holds the curve's shape, so that clients can
// draw it. The server's TrackGraph is what trains actually follow; this is only the picture.
public class TrackCurveBlockEntity extends BlockEntity {
    private Vec3[] control = null;
    // which layer the curve is drawn on (see TrackCurve)
    private int layer = 1;
    // the track it was laid with (null: not known yet, see getUpdateTag)
    private TrackMaterial material = null;
    private boolean electrified = false;

    // rebuilt from the control points whenever they change; never saved
    private TrackEdge edge = null;

    public TrackCurveBlockEntity(BlockPos pos, BlockState state) {
        super(AshenRail.TRACK_CURVE_BLOCK_ENTITY.get(), pos, state);
    }

    public void setCurve(TrackCurve curve) {
        this.control = curve.edge.control;
        this.layer = curve.layer;
        this.material = curve.material;
        this.electrified = curve.electrified;
        this.edge = null;
        this.setChanged();
    }

    public int getLayer() {
        return this.layer;
    }

    public TrackMaterial getMaterial() {
        return this.material == null ? TrackMaterial.OAK : this.material;
    }

    public boolean isElectrified() {
        return this.electrified;
    }

    // ---- the ones that are loaded, on a client --------------------------------------------------

    private static final Set<TrackCurveBlockEntity> ON_CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level.isClientSide) ON_CLIENT.add(this);
        this.draw(true);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ON_CLIENT.remove(this);
        this.draw(false);
    }

    // client: the curve that runs over this block, or null (a client does not know the curves otherwise)
    public static TrackCurveBlockEntity over(Level level, BlockPos pos) {
        for (TrackCurveBlockEntity curve : ON_CLIENT) {
            if (curve.level == level && curve.getEdge() != null && TrackCurve.blocksAlong(curve.getEdge()).containsKey(pos)) return curve;
        }
        return null;
    }

    // ---- what they look like, on a client: see TrackCurveModel ------------------------------------

    // a block's length of a curve: which one, and how many it is made of
    public record Stretch(TrackCurveBlockEntity curve, TrackEdge edge, int number, int of) {}

    // For each block, what it has to draw. (It is asked by the threads that the game draws blocks with.)
    private static final Map<BlockPos, List<Stretch>> STRETCHES = new ConcurrentHashMap<>();
    private final Set<BlockPos> drawnBy = new HashSet<>();

    public static List<Stretch> stretchesAt(BlockPos pos) {
        return STRETCHES.getOrDefault(pos, List.of());
    }

    // the world they are in has gone
    public static void forgetStretches() {
        STRETCHES.clear();
    }

    // Gives the blocks that it runs over their parts of this curve, if it is `there`, in place of those they had.
    private void draw(boolean there) {
        if (this.level == null || !this.level.isClientSide) return;

        for (BlockPos pos : this.drawnBy) {
            STRETCHES.computeIfPresent(pos, (at, all) -> {
                List<Stretch> others = all.stream().filter(stretch -> stretch.curve != this).toList();
                return others.isEmpty() ? null : others;
            });
        }
        this.redraw();
        this.drawnBy.clear();

        TrackEdge edge = there ? this.getEdge() : null;
        if (edge == null) return;

        Set<BlockPos> along = TrackCurve.blocksAlong(edge).keySet();
        int of = TrackCurve.blockLength(edge);
        for (int i = 0; i < of; i++) {
            Vec3 middle = edge.positionAt((i + 0.5d) * edge.length / of);
            BlockPos pos = Collections.min(along, Comparator.comparingDouble(block -> Vec3.atBottomCenterOf(block).subtract(middle).horizontalDistanceSqr()));
            STRETCHES.merge(pos, List.of(new Stretch(this, edge, i, of)), (all, more) -> {
                List<Stretch> both = new ArrayList<>(all);
                both.addAll(more);
                return both;
            });
            this.drawnBy.add(pos);
        }
        this.redraw();
    }

    private void redraw() {
        for (BlockPos pos : this.drawnBy) {
            this.level.sendBlockUpdated(pos, this.getBlockState(), this.getBlockState(), 0);
        }
    }

    // (its block knows its ballast, and whether it is live)
    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        boolean changed = this.getBlockState() != state;
        super.setBlockState(state);
        if (changed && this.level != null && this.level.isClientSide) this.redraw();
    }

    // the curve to draw, or null until its shape has arrived
    public TrackEdge getEdge() {
        if (this.edge == null && this.control != null) {
            this.edge = TrackEdge.curve(new java.util.UUID(0L, 0L), this.control);
        }
        return this.edge;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.control != null) {
            tag.put("Points", TrackEdge.writePoints(this.control));
            tag.putInt("Layer", this.layer);
        }
        if (this.material != null) {
            tag.putString("Material", this.material.getSerializedName());
            tag.putBoolean("Electrified", this.electrified);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.control = TrackEdge.readPoints(tag.getList("Points", Tag.TAG_DOUBLE));
        this.layer = Math.max(1, tag.getInt("Layer"));
        this.material = tag.contains("Material") ? TrackMaterial.byName(tag.getString("Material")) : null;
        this.electrified = tag.getBoolean("Electrified");
        this.edge = null;
        this.draw(true);
    }

    // the whole thing is small, so clients are simply sent everything that is saved

    @Override
    public CompoundTag getUpdateTag() {
        // (the blocks of a curve used to know its track themselves: one from then asks the graph)
        TrackGraph graph = this.material == null ? TrackGraph.get(this.level) : null;
        TrackCurve curve = graph == null ? null : graph.curveAt(this.worldPosition);
        if (curve != null) this.setCurve(curve);
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
