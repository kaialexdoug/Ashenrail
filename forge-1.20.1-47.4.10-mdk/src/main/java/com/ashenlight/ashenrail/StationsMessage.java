package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// Every station in one dimension: from the server to the players' games (see ClientStations).
public record StationsMessage(ResourceLocation dimension, List<Station> stations) {

    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.dimension);
        buffer.writeCollection(this.stations, (out, station) -> out.writeNbt(station.toTag()));
    }

    public static StationsMessage read(FriendlyByteBuf buffer) {
        return new StationsMessage(buffer.readResourceLocation(),
                buffer.readCollection(ArrayList::new, in -> Station.fromTag(in.readNbt())));
    }
}
