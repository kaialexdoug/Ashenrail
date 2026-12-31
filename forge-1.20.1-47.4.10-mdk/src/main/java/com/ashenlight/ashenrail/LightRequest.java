package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;

// Sent by a rider's game to the server when they set a light switch: in the train menu, the
// switch of the car they are riding or of every car of its train, to off, on or auto; or, with
// the power key in a car that has no power switch, that car's switch thrown over.
public class LightRequest {
    // what the switch is set to. null: thrown over - off if the lamps are lit, on if they are not.
    public final LightMode mode;
    // every car of the train, not only the one the rider is in
    public final boolean wholeTrain;

    public LightRequest(LightMode mode, boolean wholeTrain) {
        this.mode = mode;
        this.wholeTrain = wholeTrain;
    }

    // the switch of the rider's own car, thrown over
    public static LightRequest thrownOver() {
        return new LightRequest(null, false);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeByte(this.mode == null ? -1 : this.mode.id());
        buffer.writeBoolean(this.wholeTrain);
    }

    public static LightRequest read(FriendlyByteBuf buffer) {
        int id = buffer.readByte();
        boolean wholeTrain = buffer.readBoolean();
        return new LightRequest(id < 0 ? null : LightMode.byId(id), wholeTrain);
    }
}
