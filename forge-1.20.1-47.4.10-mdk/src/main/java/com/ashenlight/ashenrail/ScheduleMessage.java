package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.UUID;

// Sent by the server to a train's driver who looks at its schedule: whether it runs, what the train is
// doing, and which stop it is going to (null: none). When they open it, the schedule comes with it.
public record ScheduleMessage(CompoundTag schedule, boolean running, Component status, UUID heading) {

    static ScheduleMessage of(Autopilot pilot, boolean opens) {
        return new ScheduleMessage(opens ? pilot.schedule().toTag() : null, pilot.isRunning(), pilot.status(), pilot.isRunning() ? pilot.heading() : null);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeNbt(this.schedule);
        buffer.writeBoolean(this.running);
        buffer.writeComponent(this.status);
        buffer.writeNullable(this.heading, FriendlyByteBuf::writeUUID);
    }

    public static ScheduleMessage read(FriendlyByteBuf buffer) {
        return new ScheduleMessage(buffer.readNbt(), buffer.readBoolean(), buffer.readComponent(), buffer.readNullable(FriendlyByteBuf::readUUID));
    }
}
