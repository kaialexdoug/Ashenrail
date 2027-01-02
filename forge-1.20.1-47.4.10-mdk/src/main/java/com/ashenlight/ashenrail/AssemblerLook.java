package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

// What someone who has a train assembler's menu open is told about it (see TrainAssemblerScreen):
//
//   state  - whether it can build now, or why not: one of the numbers in TrainAssemblerBlockEntity
//   name   - what the train on the plates is called, or the one that is going to be there
//   cars   - the cars of that train, from the front to the rear
//   most   - how many it may have
//   fits   - which cars there is room for behind it: a bit for each TrainBlueprint
public record AssemblerLook(byte state, String name, List<Car> cars, int most, int fits) {
    public static final AssemblerLook NOTHING = new AssemblerLook(TrainAssemblerBlockEntity.TRACK_MISSING, "", List.of(), 0, 0);

    // entity: its entity id. blueprint, variant: their numbers (blueprint -1: one that cannot be built)
    public record Car(int entity, byte blueprint, byte variant) {}

    public boolean fits(TrainBlueprint blueprint) {
        return (this.fits >> blueprint.ordinal() & 1) != 0;
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeByte(this.state);
        buffer.writeUtf(this.name, TrainCar.NAME_LENGTH);
        buffer.writeCollection(this.cars, (to, car) -> {
            to.writeVarInt(car.entity);
            to.writeByte(car.blueprint);
            to.writeByte(car.variant);
        });
        buffer.writeVarInt(this.most);
        buffer.writeVarInt(this.fits);
    }

    public static AssemblerLook read(FriendlyByteBuf buffer) {
        return new AssemblerLook(buffer.readByte(), buffer.readUtf(TrainCar.NAME_LENGTH),
                buffer.readCollection(ArrayList::new, from -> new Car(from.readVarInt(), from.readByte(), from.readByte())),
                buffer.readVarInt(), buffer.readVarInt());
    }

    // sent by the server whenever it changes
    public record Message(int menu, AssemblerLook look) {
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(this.menu);
            this.look.write(buffer);
        }

        public static Message read(FriendlyByteBuf buffer) {
            return new Message(buffer.readVarInt(), AssemblerLook.read(buffer));
        }
    }
}
