package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;

// A player has clicked a track with a Station Marker: the server tells their game where the plate goes, and
// it asks for the station's name (see StationScreen). Nothing is there yet but for that player to see; the
// station comes to be when they save it.
public record StationPrompt(Station station) {

    public void write(FriendlyByteBuf buffer) {
        buffer.writeNbt(this.station.toTag());
    }

    public static StationPrompt read(FriendlyByteBuf buffer) {
        return new StationPrompt(Station.fromTag(buffer.readNbt()));
    }
}
