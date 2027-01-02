package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

// Sent by the game of a train's driver to the server: to open the schedule of their train, to hear how it is
// doing while they look at it, to keep what they have changed, to start it, or to stop it (see
// ScheduleScreen). schedule: for SAVE and START, as they have it now.
public record ScheduleRequest(What what, CompoundTag schedule) {
    public enum What { OPEN, LOOK, SAVE, START, STOP }

    public ScheduleRequest(What what) {
        this(what, new CompoundTag());
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(this.what);
        buffer.writeNbt(this.schedule);
    }

    public static ScheduleRequest read(FriendlyByteBuf buffer) {
        What what = buffer.readEnum(What.class);
        CompoundTag schedule = buffer.readNbt();
        return new ScheduleRequest(what, schedule == null ? new CompoundTag() : schedule);
    }

    public void handle(ServerPlayer player) {
        if (player == null || !(player.getVehicle() instanceof TrainCar car) || !car.isDriver(player)) return;

        Autopilot pilot = Autopilot.of(car);
        switch (this.what) {
            // (it comes in place of the train menu)
            case OPEN -> {
                if (player.containerMenu != player.inventoryMenu) player.doCloseContainer();
            }
            case SAVE -> pilot.write(Schedule.fromTag(this.schedule));
            case START -> {
                pilot.write(Schedule.fromTag(this.schedule));
                pilot.start();
            }
            case STOP -> pilot.stop();
            case LOOK -> {}
        }
        if (this.what == What.SAVE || this.what == What.START) return;
        NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), ScheduleMessage.of(pilot, this.what == What.OPEN));
    }
}
