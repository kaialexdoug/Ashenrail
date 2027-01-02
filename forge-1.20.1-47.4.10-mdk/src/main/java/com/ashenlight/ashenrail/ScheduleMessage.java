package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.UUID;

// Sent by the server to a train's driver who looks at its schedule: what the train is doing, and which stop
// it is going to (null: none). When they open it, the schedule comes with it.
public record ScheduleMessage(CompoundTag schedule, Component status, UUID heading) {

    static ScheduleMessage of(Autopilot pilot, boolean opens) {
        return new ScheduleMessage(opens ? pilot.schedule().toTag() : null, pilot.status(), pilot.state() == Autopilot.State.READY ? null : pilot.heading());
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeNbt(this.schedule);
        buffer.writeComponent(this.status);
        buffer.writeNullable(this.heading, FriendlyByteBuf::writeUUID);
    }

    public static ScheduleMessage read(FriendlyByteBuf buffer) {
        return new ScheduleMessage(buffer.readNbt(), buffer.readComponent(), buffer.readNullable(FriendlyByteBuf::readUUID));
    }
}
