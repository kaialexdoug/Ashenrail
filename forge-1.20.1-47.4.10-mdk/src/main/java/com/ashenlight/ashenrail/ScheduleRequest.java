package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

// Sent by the game of a train's driver to the server. From the train menu (see SchedulePanel): to open the
// schedule of their train, to run it, to pause it, or to set it back to its beginning. From the schedule's
// menu (see ScheduleScreen): to hear how the train is doing while they look at it, to keep what they have
// changed, and to hear of the other trains (see ImportScreen). schedule: for SAVE, as they have it now.
public record ScheduleRequest(What what, CompoundTag schedule) {
    public enum What { OPEN, RUN, PAUSE, RESET, LOOK, SAVE, TRAINS }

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
            case RUN -> pilot.start(player);
            case PAUSE -> pilot.pause();
            case RESET -> pilot.reset();
            case SAVE -> pilot.write(Schedule.fromTag(this.schedule));
            case TRAINS -> TrainRoutesMessage.sendAll(player, car);
            case OPEN, LOOK -> {
                // (it comes in place of the train menu)
                if (this.what == What.OPEN && player.containerMenu != player.inventoryMenu) player.doCloseContainer();
                NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), ScheduleMessage.of(pilot, this.what == What.OPEN));
            }
        }
    }
}
