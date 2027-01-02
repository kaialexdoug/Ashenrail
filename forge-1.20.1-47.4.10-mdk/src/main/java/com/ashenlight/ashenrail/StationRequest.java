package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

// What a player does with a station: a new one that they have given a name, one that they have changed, or
// one whose plate they have knocked off. Sent by their game; the server looks at everything again itself.
public record StationRequest(What what, Station station) {
    public enum What { ADD, CHANGE, REMOVE }

    // from how far away it can be done, in blocks (a little further than an arm reaches: a player can have
    // been pushed on since they opened the menu)
    private static final double REACH = 12.0d;

    public void write(FriendlyByteBuf buffer) {
        buffer.writeEnum(this.what);
        buffer.writeNbt(this.station.toTag());
    }

    public static StationRequest read(FriendlyByteBuf buffer) {
        What what = buffer.readEnum(What.class);
        CompoundTag tag = buffer.readNbt();
        return new StationRequest(what, tag == null ? null : Station.fromTag(tag));
    }

    void handle(ServerPlayer player) {
        if (player == null || this.station == null || !player.mayBuild()) return;
        ServerLevel level = player.serverLevel();
        Stations stations = Stations.get(level);

        Station known = this.what == What.ADD ? this.onTrack(level) : stations.byId(this.station.id());
        if (known == null || known.place().distanceToSqr(player.position()) > REACH * REACH) return;

        switch (this.what) {
            case REMOVE -> stations.remove(level, known.id(), !player.isCreative());
            case CHANGE -> put(stations, this.named(stations, known));
            case ADD -> {
                if (stations.byId(known.id()) != null) return;
                if (stations.isTaken(known.place())) {
                    player.displayClientMessage(Component.translatable("message.ashenrail.station.taken"), true);
                    return;
                }
                if (!useMarker(player)) return;
                put(stations, this.named(stations, known));
                Vec3 place = known.place();
                level.playSound(null, place.x, place.y, place.z, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.8f, 1.3f);
            }
        }
    }

    // the new station as the track has it, or null if there is no such place on a track
    private Station onTrack(ServerLevel level) {
        Station.Spot spot = this.station.spot();
        if (!level.isLoaded(BlockPos.containing(this.station.place()))) return null;
        TrackGraph graph = TrackGraph.get(level);
        TrackEdge edge = spot.curve() == null && (spot.pos() == null || spot.shape() == null) ? null : spot.edge(graph);
        if (edge == null) return null;
        return StationMarkerItem.station(this.station.id(), edge, spot.pos(), edge.isCurve() ? this.station.place() : Vec3.atBottomCenterOf(spot.pos()));
    }

    private Station named(Stations stations, Station known) {
        String written = this.station.name().strip();
        if (written.isEmpty()) written = known.name().isEmpty() ? "New Station" : known.name();
        if (written.length() > Station.NAME_LENGTH) written = written.substring(0, Station.NAME_LENGTH).strip();

        boolean platforms = this.station.platforms();
        String name = Stations.freeName(stations.all(), known.id(), written, platforms);
        int platform = Math.max(1, Math.min(Station.MOST_PLATFORMS, this.station.platform()));
        if (platforms && Stations.isPlatformTaken(stations.all(), known.id(), name, platform)) {
            platform = Stations.freePlatform(stations.all(), known.id(), name);
        }
        return known.with(name, platforms, platforms ? platform : 1, this.station.color());
    }

    // (the other platforms of the station get its color too)
    private static void put(Stations stations, Station station) {
        stations.put(station);
        if (!station.platforms()) return;
        for (Station other : List.copyOf(stations.all())) {
            if (other.platforms() && other.name().equals(station.name()) && other.color() != station.color()) {
                stations.put(other.with(other.name(), true, other.platform(), station.color()));
            }
        }
    }

    // takes one marker from the player: from their hands first. False if they have none.
    private static boolean useMarker(ServerPlayer player) {
        if (player.isCreative()) return true;

        ItemStack found = player.getMainHandItem();
        if (!found.is(AshenRail.STATION_MARKER.get())) found = player.getOffhandItem();
        for (int i = 0; i < player.getInventory().getContainerSize() && !found.is(AshenRail.STATION_MARKER.get()); i++) {
            found = player.getInventory().getItem(i);
        }
        if (!found.is(AshenRail.STATION_MARKER.get())) return false;
        found.shrink(1);
        return true;
    }
}
