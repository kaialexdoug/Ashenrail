package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.Vec3;

// Which way a track block runs. Every shape goes through the centre of its block, from end A
// to end B; stepX / stepZ is the block you land on by continuing past end B.
//
// The straight shapes meet the middle of a block edge. The diagonal ones run corner to corner,
// so a diagonal line of track is blocks touching at their corners.
public enum TrackShape implements StringRepresentable {
    Z("z", 0, 1),          // north - south
    X("x", 1, 0),          // west - east
    NW_SE("nw_se", 1, 1),  // north-west corner - south-east corner
    NE_SW("ne_sw", -1, 1); // north-east corner - south-west corner

    private final String name;
    public final int stepX;
    public final int stepZ;

    TrackShape(String name, int stepX, int stepZ) {
        this.name = name;
        this.stepX = stepX;
        this.stepZ = stepZ;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public static TrackShape byName(String name) {
        for (TrackShape shape : values()) {
            if (shape.name.equals(name)) return shape;
        }
        return Z;
    }

    public boolean isDiagonal() {
        return this.stepX != 0 && this.stepZ != 0;
    }

    public Vec3 endA(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5d - this.stepX * 0.5d, pos.getY(), pos.getZ() + 0.5d - this.stepZ * 0.5d);
    }

    public Vec3 endB(BlockPos pos) {
        return new Vec3(pos.getX() + 0.5d + this.stepX * 0.5d, pos.getY(), pos.getZ() + 0.5d + this.stepZ * 0.5d);
    }

    // unit vector from end A to end B
    public Vec3 direction() {
        return new Vec3(this.stepX, 0.0d, this.stepZ).normalize();
    }

    // the next block along the track: offset 1 is past end B, offset -1 is past end A
    public BlockPos offset(BlockPos pos, int offset) {
        return pos.offset(this.stepX * offset, 0, this.stepZ * offset);
    }

    // Picks the shape closest to the way something is looking. Minecraft yaw: 0 = south (+z),
    // 90 = west (-x), so 45 looks south-west and lays a north-east to south-west track.
    public static TrackShape fromYaw(float yaw) {
        int octant = Math.floorMod(Math.round(yaw / 45.0f), 8);
        return switch (octant) {
            case 0, 4 -> Z;
            case 2, 6 -> X;
            case 1, 5 -> NE_SW;
            default -> NW_SE;
        };
    }
}
