package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// Where the train assemblers in one dimension build their trains: from the server to the players' games (see MapMarks).
public record AssemblersMessage(ResourceLocation dimension, List<Vec3> plates) {

    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.dimension);
        buffer.writeCollection(this.plates, (out, middle) -> {
            out.writeDouble(middle.x);
            out.writeDouble(middle.y);
            out.writeDouble(middle.z);
        });
    }

    public static AssemblersMessage read(FriendlyByteBuf buffer) {
        return new AssemblersMessage(buffer.readResourceLocation(),
                buffer.readCollection(ArrayList::new, in -> new Vec3(in.readDouble(), in.readDouble(), in.readDouble())));
    }
}
