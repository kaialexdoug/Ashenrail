package com.ashenlight.ashenrail;

import net.minecraft.util.StringRepresentable;

// The switch lever beside a block of train track (see TrackBlock.LEVER). A block has one when
// a junction begins at one of its ends: the track graph puts it there, and takes it away again
// (see the levers in TrackGraph). It is only to look at: trains are steered by their drivers.
//
// Left and right are those of the way the block's track runs, from its end A to its end B
// (see TrackShape): for track that runs north to south, the left is the east.
public enum TrackLever implements StringRepresentable {
    NONE("none"),
    LEFT("left"),
    RIGHT("right");

    private final String name;

    TrackLever(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
