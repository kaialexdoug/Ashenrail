package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// Sits in the anchor filler block of a curve and holds the curve's shape, so that clients can
// draw it. The server's TrackGraph is what trains actually follow; this is only the picture.
public class TrackCurveBlockEntity extends BlockEntity {
    private Vec3[] control = null;
    // which layer the curve is drawn on (see TrackCurve)
    private int layer = 1;

    // rebuilt from the control points whenever they change; never saved
    private TrackEdge edge = null;

    // Client only: the bent track models, kept here by TrackCurveRenderer so they are worked out
    // once rather than every frame. Plain Object so that this class never mentions client code.
    public Object clientMesh = null;

    public TrackCurveBlockEntity(BlockPos pos, BlockState state) {
        super(AshenRail.TRACK_CURVE_BLOCK_ENTITY.get(), pos, state);
    }

    public void setControl(Vec3[] control, int layer) {
        this.control = control;
        this.layer = layer;
        this.edge = null;
        this.clientMesh = null;
        this.setChanged();
    }

    public int getLayer() {
        return this.layer;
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
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.control = TrackEdge.readPoints(tag.getList("Points", Tag.TAG_DOUBLE));
        this.layer = Math.max(1, tag.getInt("Layer"));
        this.edge = null;
        this.clientMesh = null;
    }

    // the whole thing is small, so clients are simply sent everything that is saved

    @Override
    public CompoundTag getUpdateTag() {
        return this.saveWithoutMetadata();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // The curve reaches far outside this one block. Without this the renderer would stop
    // drawing it as soon as the anchor block itself left the screen.
    @Override
    public AABB getRenderBoundingBox() {
        if (this.control == null) return super.getRenderBoundingBox();

        AABB box = new AABB(this.control[0], this.control[0]);
        for (Vec3 point : this.control) {
            box = box.minmax(new AABB(point, point));
        }
        return box.inflate(1.5d);
    }
}
