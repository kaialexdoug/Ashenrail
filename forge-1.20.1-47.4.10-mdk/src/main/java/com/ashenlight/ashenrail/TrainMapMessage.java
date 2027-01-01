package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Sent by the server to every player's game: where train cars of one dimension are, to draw on a
// map (see TrainMapSync, which sends them, and TrainMapBoxes, which keeps them).
public class TrainMapMessage {
    // a car the map shows:
    //   entity        - its entity id, for a player's game that has the car itself (-1: it is not loaded)
    //   x, z, yaw     - where it is, in blocks, and which way its nose points, in degrees
    //   length, width - how big it is, in blocks
    //   color         - the number of its dye colour (-1: it has none)
    //   train         - what its train is called (empty: it has no name)
    public record Car(UUID id, int entity, float x, float z, float yaw, float length, float width, byte color, String train) {}

    public final ResourceLocation dimension;
    // true if these are all the cars there are: whatever else was known of is gone
    public final boolean all;
    // the cars that are new, or have moved
    public final List<Car> cars;
    // the ones that are no longer there
    public final List<UUID> gone;

    public TrainMapMessage(ResourceLocation dimension, boolean all, List<Car> cars, List<UUID> gone) {
        this.dimension = dimension;
        this.all = all;
        this.cars = cars;
        this.gone = gone;
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(this.dimension);
        buffer.writeBoolean(this.all);
        buffer.writeCollection(this.cars, (to, car) -> {
            to.writeUUID(car.id());
            // (one more, so that -1 is a small number too)
            to.writeVarInt(car.entity() + 1);
            to.writeFloat(car.x());
            to.writeFloat(car.z());
            to.writeFloat(car.yaw());
            to.writeFloat(car.length());
            to.writeFloat(car.width());
            to.writeByte(car.color());
            to.writeUtf(car.train(), TrainCar.NAME_LENGTH);
        });
        buffer.writeCollection(this.gone, FriendlyByteBuf::writeUUID);
    }

    public static TrainMapMessage read(FriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        boolean all = buffer.readBoolean();
        List<Car> cars = buffer.readCollection(ArrayList::new, from -> new Car(from.readUUID(), from.readVarInt() - 1,
                from.readFloat(), from.readFloat(), from.readFloat(), from.readFloat(), from.readFloat(), from.readByte(), from.readUtf(TrainCar.NAME_LENGTH)));
        List<UUID> gone = buffer.readCollection(ArrayList::new, FriendlyByteBuf::readUUID);
        return new TrainMapMessage(dimension, all, cars, gone);
    }
}
