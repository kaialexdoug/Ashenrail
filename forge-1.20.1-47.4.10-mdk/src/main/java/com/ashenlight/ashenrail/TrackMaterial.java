package com.ashenlight.ashenrail;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

// What the sleepers of a track are made of. There is a train track and a powered train track
// of each: the same track, with other sleepers.
//
// The models, names and drops of them all are made by model_tools/TrackModelBuilder.js, which
// has this same list (with the game's texture for each). A material added or taken away here
// has to be added or taken away there too, and the tool run again: it says so if the two
// lists differ.
public enum TrackMaterial implements StringRepresentable {
    // planks
    OAK, SPRUCE, BIRCH, JUNGLE, ACACIA, DARK_OAK, MANGROVE, CHERRY, BAMBOO, CRIMSON, WARPED,
    // stone
    STONE, DEEPSLATE, GRANITE, DIORITE, ANDESITE, CALCITE, TUFF, DRIPSTONE, BLACKSTONE, BASALT, END_STONE;

    private final String id = this.name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return this.id;
    }

    // What the track with these sleepers is called in the files. Oak was once the only track
    // there was, and keeps the names it had then ("narrow_track" at first): track laid in a
    // world is saved under its name, and would be lost if the name changed.
    public String trackId(boolean powered) {
        if (this == OAK) return powered ? "powered_train_track" : "narrow_track";
        return this.id + (powered ? "_powered_train_track" : "_train_track");
    }

    // (oak, for a name that is not one of them: what every track was before there were others)
    public static TrackMaterial byName(String name) {
        for (TrackMaterial material : values()) {
            if (material.id.equals(name)) return material;
        }
        return OAK;
    }
}
