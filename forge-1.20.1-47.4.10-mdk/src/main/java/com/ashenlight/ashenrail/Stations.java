package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Every station in one dimension. They are on the server and are saved with the world; the players' games
// are told all of them, whenever they change (see ClientStations).
//
// A station is on a track, and goes when that track goes: whenever the tracks have changed, each station is
// looked at, and one that has no track under it any more leaves its flag behind.
public class Stations extends SavedData {
    private static final String DATA_NAME = "ashenrail_stations";

    // no two plates are nearer to each other than this, in blocks
    private static final double APART = 0.9d;

    private final Map<UUID, Station> stations = new LinkedHashMap<>();

    // the tracks as they were when the stations were last looked at (see TrackGraph.getRevision)
    private int seenRevision = -1;
    // whether the players have to be told
    private boolean changed = false;
    // when a player in creative mode last broke a track: they get no flags from it
    private long freelyBroken = -100L;

    // server only - returns null on the client
    public static Stations get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) return null;
        return serverLevel.getDataStorage().computeIfAbsent(Stations::load, Stations::new, DATA_NAME);
    }

    public Collection<Station> all() {
        return this.stations.values();
    }

    public Station byId(UUID id) {
        return this.stations.get(id);
    }

    public boolean isTaken(Vec3 place) {
        for (Station station : this.stations.values()) {
            if (station.place().distanceToSqr(place) < APART * APART) return true;
        }
        return false;
    }

    // a new station, or one that has another name or number now
    public void put(Station station) {
        this.stations.put(station.id(), station);
        this.changed();
    }

    // takes the plate off the track. The flag falls beside it, if it is to.
    public void remove(ServerLevel level, UUID id, boolean drops) {
        Station station = this.stations.remove(id);
        if (station == null) return;
        this.changed();

        Vec3 place = station.place();
        if (!level.isLoaded(BlockPos.containing(place))) return;
        level.playSound(null, place.x, place.y, place.z, SoundEvents.METAL_BREAK, SoundSource.BLOCKS, 0.8f, 1.3f);
        if (drops) {
            ItemEntity flag = new ItemEntity(level, place.x, place.y + 0.25d, place.z, new ItemStack(AshenRail.STATION_MARKER.get()));
            flag.setDefaultPickUpDelay();
            level.addFreshEntity(flag);
        }
    }

    private void changed() {
        this.changed = true;
        this.setDirty();
    }

    public void brokenFreely(Level level) {
        this.freelyBroken = level.getGameTime();
    }

    // every tick, once the tracks are done with it (see ServerEvents)
    public void tick(ServerLevel level, TrackGraph graph) {
        if (this.seenRevision != graph.getRevision()) {
            this.seenRevision = graph.getRevision();
            for (Station station : new ArrayList<>(this.stations.values())) {
                if (station.spot().edge(graph) == null) this.remove(level, station.id(), level.getGameTime() - this.freelyBroken > 1L);
            }
        }
        if (this.changed) {
            this.changed = false;
            NetworkPacket.CHANNEL.send(PacketDistributor.ALL.noArg(), this.message(level));
        }
    }

    private StationsMessage message(ServerLevel level) {
        return new StationsMessage(level.dimension().location(), new ArrayList<>(this.stations.values()));
    }

    // a player has joined: they are told the stations of every dimension that has any
    public static void sendAll(ServerPlayer player) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Stations stations = get(level);
            if (!stations.stations.isEmpty()) NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), stations.message(level));
        }
    }

    // ---- names --------------------------------------------------------------------------------------
    //
    // Stations all have different names: one that is given a name that is there already gets a number behind
    // it, "Central (1)". Only the platforms of one station share its name, and they differ in their numbers.
    // (The server goes by this, and a player's game does too, to show it while they write.)

    private static final Pattern NUMBERED = Pattern.compile("(.+) \\(\\d+\\)");

    // The name that a station gets if `wanted` is written for it. self: the station itself, which does not
    // count, or null for a new one.
    public static String freeName(Collection<Station> all, UUID self, String wanted, boolean platforms) {
        boolean taken = false;
        for (Station other : all) {
            if (!other.id().equals(self) && other.name().equals(wanted) && !(platforms && other.platforms())) taken = true;
        }
        if (!taken) return wanted;

        Matcher numbered = NUMBERED.matcher(wanted);
        String stem = numbered.matches() ? numbered.group(1) : wanted;
        for (int number = 1; ; number++) {
            String name = stem + " (" + number + ")";
            boolean free = true;
            for (Station other : all) free &= other.id().equals(self) || !other.name().equals(name);
            if (free) return name;
        }
    }

    public static boolean isPlatformTaken(Collection<Station> all, UUID self, String name, int platform) {
        for (Station other : all) {
            if (!other.id().equals(self) && other.platforms() && other.name().equals(name) && other.platform() == platform) return true;
        }
        return false;
    }

    public static int freePlatform(Collection<Station> all, UUID self, String name) {
        int platform = 1;
        while (isPlatformTaken(all, self, name, platform)) platform++;
        return platform;
    }

    // ---- saving -------------------------------------------------------------------------------------

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Station station : this.stations.values()) list.add(station.toTag());
        tag.put("Stations", list);
        return tag;
    }

    private static Stations load(CompoundTag tag) {
        Stations stations = new Stations();
        ListTag list = tag.getList("Stations", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            Station station = Station.fromTag(list.getCompound(i));
            if (station != null) stations.stations.put(station.id(), station);
        }
        return stations;
    }
}
