package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// Sent by the server to every player's game: the tracks of one dimension, as lines to draw on
// a map (see TrackMapSync, which sends them, and TrackMapLines, which keeps them). A dimension
// with a lot of track is sent in several parts.
public class TrackMapMessage {
    public final ResourceLocation dimension;
    // which part this is, counted from 0, and how many there are
    public final int part;
    public final int parts;
    // each line is {x, z, x, z, ...}: the points it runs through, in blocks
    public final List<float[]> lines;

    public TrackMapMessage(ResourceLocation dimension, int part, int parts, List<float[]> lines) {
        this.dimension = dimension;
        this.part = part;
        this.parts = parts;
        this.lines = lines;
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.dimension);
        buffer.writeVarInt(this.part);
        buffer.writeVarInt(this.parts);
        buffer.writeVarInt(this.lines.size());
        for (float[] line : this.lines) {
            buffer.writeVarInt(line.length);
            for (float number : line) buffer.writeFloat(number);
        }
    }

    public static TrackMapMessage read(FriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        int part = buffer.readVarInt();
        int parts = buffer.readVarInt();

        int count = buffer.readVarInt();
        List<float[]> lines = new ArrayList<>(Math.min(count, 4096));
        for (int i = 0; i < count; i++) {
            float[] line = new float[Math.min(buffer.readVarInt(), buffer.readableBytes() / 4)];
            for (int n = 0; n < line.length; n++) line[n] = buffer.readFloat();
            lines.add(line);
        }
        return new TrackMapMessage(dimension, part, parts, lines);
    }
}
