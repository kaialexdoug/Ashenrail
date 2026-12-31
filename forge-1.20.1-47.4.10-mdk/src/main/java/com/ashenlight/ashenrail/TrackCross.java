package com.ashenlight.ashenrail;

import net.minecraft.util.StringRepresentable;

// The second track in a block of train track: the one that was laid across the track that was
// there, if one was (see TrackBlock.CROSS). It runs one of the ways a track can, or there is
// none.
public enum TrackCross implements StringRepresentable {
    NONE("none", null),
    Z("z", TrackShape.Z),
    X("x", TrackShape.X),
    NW_SE("nw_se", TrackShape.NW_SE),
    NE_SW("ne_sw", TrackShape.NE_SW);

    private final String name;
    // the way the crossing track runs, or null for none
    public final TrackShape shape;

    TrackCross(String name, TrackShape shape) {
        this.name = name;
        this.shape = shape;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public static TrackCross of(TrackShape shape) {
        for (TrackCross cross : values()) {
            if (cross.shape == shape) return cross;
        }
        return NONE;
    }
}
