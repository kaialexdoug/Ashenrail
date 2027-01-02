package com.ashenlight.ashenrail;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

// What the sleepers of a track are made of. There is a train track and a powered train track
// of each: the same track, with other sleepers. Slab track has none: its rails are bolted to a
// slab, and it is the slab that is made of this.
//
// The models, names and drops of them all are made by model_tools/TrackModelBuilder.js, which
// has this same list (with the game's texture for each). A material added or taken away here
// has to be added or taken away there too, and the tool run again: it says so if the two
// lists differ.
public enum TrackMaterial implements StringRepresentable {
    // planks
    OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, BAMBOO, CRIMSON, WARPED,
    // stone
    STONE, DEEPSLATE, GRANITE, DIORITE, ANDESITE, CALCITE, TUFF, DRIPSTONE, BLACKSTONE, BASALT, END_STONE,
    // slabs of the same stones
    STONE_SLAB, DEEPSLATE_SLAB, GRANITE_SLAB, DIORITE_SLAB, ANDESITE_SLAB, CALCITE_SLAB, TUFF_SLAB, DRIPSTONE_SLAB,
    BLACKSTONE_SLAB, BASALT_SLAB, END_STONE_SLAB,
    // and of concrete
    WHITE_CONCRETE_SLAB, ORANGE_CONCRETE_SLAB, MAGENTA_CONCRETE_SLAB, LIGHT_BLUE_CONCRETE_SLAB, YELLOW_CONCRETE_SLAB,
    LIME_CONCRETE_SLAB, PINK_CONCRETE_SLAB, GRAY_CONCRETE_SLAB, LIGHT_GRAY_CONCRETE_SLAB, CYAN_CONCRETE_SLAB,
    PURPLE_CONCRETE_SLAB, BLUE_CONCRETE_SLAB, BROWN_CONCRETE_SLAB, GREEN_CONCRETE_SLAB, RED_CONCRETE_SLAB, BLACK_CONCRETE_SLAB;

    private static final String SLAB = "_slab";

    private final String id = this.name().toLowerCase(Locale.ROOT);

    public boolean isSlab() {
        return this.id.endsWith(SLAB);
    }

    @Override
    public String getSerializedName() {
        return this.id;
    }

    // What the track with these sleepers, or this slab, is called in the files. Oak was once the only track
    // there was, and keeps the names it had then ("narrow_track" at first): track laid in a
    // world is saved under its name, and would be lost if the name changed.
    public String trackId(boolean powered) {
        if (this == OAK) return powered ? "powered_train_track" : "narrow_track";
        String material = this.isSlab() ? this.id.substring(0, this.id.length() - SLAB.length()) : this.id;
        return material + (powered ? "_powered" : "") + (this.isSlab() ? "_slab_track" : "_train_track");
    }

    // (oak, for a name that is not one of them: what every track was before there were others)
    public static TrackMaterial byName(String name) {
        for (TrackMaterial material : values()) {
            if (material.id.equals(name)) return material;
        }
        return OAK;
    }
}
