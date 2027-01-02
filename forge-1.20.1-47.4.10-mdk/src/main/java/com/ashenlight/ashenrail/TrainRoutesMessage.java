package com.ashenlight.ashenrail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Sent by the server to a train's driver who wants to take routes from another train (see ImportScreen):
// one of these for every train there is, with a schedule or without one. trains: how many of them come in
// all. If that is none, one comes all the same, to say so.
public record TrainRoutesMessage(int trains, Component title, double distance, CompoundTag schedule) {

    // every other train in this dimension that has a locomotive, the nearest first
    static void sendAll(ServerPlayer player, TrainCar own) {
        List<TrainRoutesMessage> trains = new ArrayList<>();
        for (List<TrainCar> train : TrainYard.get(player.serverLevel()).trains()) {
            TrainCar locomotive = train.stream().filter(TrainCar::isLocomotive).findFirst().orElse(null);
            if (locomotive == null || train.contains(own)) continue;

            // (a train without a name: what pulls it, and how long it is)
            String name = locomotive.getTrainName();
            Component title = !name.isEmpty() ? Component.literal(name) : train.size() == 1 ? locomotive.getType().getDescription()
                    : Component.translatable("gui.ashenrail.schedule.import.train", locomotive.getType().getDescription(), train.size());
            double distance = Double.POSITIVE_INFINITY;
            for (TrainCar car : train) distance = Math.min(distance, car.position().subtract(player.position()).multiply(1.0d, 0.0d, 1.0d).length());
            trains.add(new TrainRoutesMessage(0, title, distance, Autopilot.of(locomotive).schedule().toTag()));
        }
        trains.sort(Comparator.comparingDouble(TrainRoutesMessage::distance));

        if (trains.isEmpty()) trains.add(new TrainRoutesMessage(0, Component.empty(), 0.0d, null));
        for (TrainRoutesMessage train : trains) {
            int of = train.schedule == null ? 0 : trains.size();
            NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new TrainRoutesMessage(of, train.title, train.distance, train.schedule));
        }
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.trains);
        buffer.writeComponent(this.title);
        buffer.writeDouble(this.distance);
        buffer.writeNbt(this.schedule);
    }

    public static TrainRoutesMessage read(FriendlyByteBuf buffer) {
        return new TrainRoutesMessage(buffer.readVarInt(), buffer.readComponent(), buffer.readDouble(), buffer.readNbt());
    }
}
