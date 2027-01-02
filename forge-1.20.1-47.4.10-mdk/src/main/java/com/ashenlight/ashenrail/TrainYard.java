package com.ashenlight.ashenrail;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Every train car of one dimension, wherever it is.
//
// The game only has the things in the chunks that are loaded, and a train can be long, and go far. So a car
// whose chunk is not loaded is not put away with that chunk, as everything else is: it is taken out of the
// world, and is kept here, on its track and coupled to its train (see TrainCar.isAway). As soon as the chunk
// it is in is there again, it is put back. A train that runs by its schedule, or that is partly in the
// world, goes on all the same: here its cars that are away are moved on.
//
// This is also what saves the cars, all of them, train by train. They are not in the files of the chunks.
// (A train comes back standing, and a schedule sets it going again: how fast it went is not saved.)
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public final class TrainYard extends SavedData {
    private static final String DATA_NAME = "ashenrail_trains";

    private final Map<UUID, TrainCar> cars = new LinkedHashMap<>();

    static TrainYard get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(tag -> load(level, tag), TrainYard::new, DATA_NAME);
    }

    Collection<TrainCar> all() {
        return this.cars.values();
    }

    boolean knows(UUID id) {
        return this.cars.containsKey(id);
    }

    // the cars of every train, from its front to its rear
    List<List<TrainCar>> trains() {
        List<List<TrainCar>> trains = new ArrayList<>();
        Set<TrainCar> seen = new HashSet<>();
        for (TrainCar car : this.cars.values()) {
            if (!seen.contains(car)) {
                trains.add(car.getGroupCars());
                seen.addAll(car.getGroupCars());
            }
        }
        return trains;
    }

    // the car is no more
    void forget(TrainCar car) {
        if (this.cars.remove(car.getUUID(), car)) this.setDirty();
    }

    // ---- cars that come into the world ------------------------------------------------------------

    // (A world from before there was this has its cars in the files of its chunks. They are taken over from
    // there; and if the game should stop before such a chunk is saved without them, they come a second time,
    // and are turned away.)
    @SubscribeEvent
    public static void onEntityJoined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        if (event.getEntity() instanceof TrainCar car) {
            TrainYard yard = get(level);
            TrainCar known = yard.cars.putIfAbsent(car.getUUID(), car);
            if (known == null) {
                yard.tookOver |= event.loadedFromDisk();
            } else if (known != car) {
                car.forgetTrack();
                event.setCanceled(true);
            }
        } else if (event.loadedFromDisk() && event.getEntity().getVehicle() instanceof TrainCar car && get(level).cars.get(car.getUUID()) != car) {
            event.setCanceled(true);
        }
    }

    // whether some were taken over from a chunk, and are not saved here yet
    private boolean tookOver = false;

    // The cars of such a world that nobody has come near yet stand on the tracks unseen. The players' maps
    // know where they are (see TrainMapSync): their chunks are loaded for a moment, once.
    private static final TicketType<ChunkPos> FETCH = TicketType.create("ashenrail_fetch", Comparator.comparingLong(ChunkPos::toLong), 200);
    private boolean fetched = false;

    private void fetch(ServerLevel level) {
        this.fetched = true;
        Set<ChunkPos> chunks = new HashSet<>();
        for (TrainMapMessage.Car car : TrainMapSync.get(level).known()) {
            if (!this.knows(car.id())) chunks.add(new ChunkPos(BlockPos.containing(car.x(), 0.0d, car.z())));
        }
        // (so that what is in them ticks: the cars have to find each other)
        for (ChunkPos chunk : chunks) level.getChunkSource().addRegionTicket(FETCH, chunk, 2, chunk);
    }

    // ---- every tick -------------------------------------------------------------------------------

    // how often a car that is away looks for its track again, if that was changed, in ticks
    private static final int LOOK_FOR_TRACK = 20;

    // called at the end of every tick, when the world has moved on everything that is in it
    void tick(ServerLevel level) {
        if (!this.fetched) this.fetch(level);
        if (this.cars.isEmpty()) return;

        // those that the world did not move on: in a chunk that is not loaded, or too far from any player
        List<TrainCar> cars = new ArrayList<>(this.cars.values());
        for (TrainCar car : cars) {
            if (car.hasTicked()) continue;
            if (goesOn(car)) car.tickAlone();
            else if (car.isAway() && level.getGameTime() % LOOK_FOR_TRACK == 0) car.followTrack();
        }

        for (TrainCar car : cars) {
            boolean here = level.areEntitiesLoaded(car.chunkPosition().toLong());
            if (car.isAway() && here) car.comeBack(level);
            else if (!car.isAway() && !here && !car.isRemoved() && !car.carriesPlayer()) car.goAway();
        }

        if (this.tookOver) {
            this.tookOver = false;
            level.getDataStorage().save();
        }
    }

    // (a train that nobody drives, and that is not in the world at all, stands still until it is)
    private static boolean goesOn(TrainCar car) {
        List<TrainCar> train = car.getGroupCars();
        if (Autopilot.driving(train) != null) return true;
        for (TrainCar other : train) {
            if (other.hasTicked() || other.carriesPlayer()) return true;
        }
        return false;
    }

    // ---- someone who leaves the game in a car -----------------------------------------------------
    //
    // The car stays with its train. Whoever was in it sits in it again when they come back, if it is still
    // where they left it.

    @SubscribeEvent
    public static void onPlayerLeft(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity().getVehicle() instanceof TrainCar car && !event.getEntity().level().isClientSide) car.keepSeat(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        ServerLevel level = player.serverLevel();
        for (TrainCar car : get(level).cars.values()) {
            if (!car.keepsSeatOf(player) || player.getVehicle() == car) continue;
            if (player.isPassenger() || car.isDerailed() || player.distanceTo(car) > car.getCarLength() + 1.0d) {
                car.giveUpSeatOf(player);
                continue;
            }
            if (car.isAway()) car.comeBack(level);
            if (player.startRiding(car)) continue;
            car.giveUpSeatOf(player);
        }
    }

    // ---- saving -----------------------------------------------------------------------------------

    // (they move all the time)
    @Override
    public boolean isDirty() {
        return super.isDirty() || !this.cars.isEmpty();
    }

    // (All the trains are in this one file. So it is not written over, but put in the place of the last one
    // once it is complete; and that one is kept.)
    @Override
    public void save(File file) {
        if (!this.isDirty()) return;
        File written = new File(file.getPath() + "_new");
        super.save(written);
        if (written.exists()) Util.safeReplaceFile(file, written, new File(file.getPath() + "_old"));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag trains = new ListTag();
        for (List<TrainCar> train : this.trains()) {
            ListTag list = new ListTag();
            for (TrainCar car : train) {
                CompoundTag entry = new CompoundTag();
                if (!car.saveAsPassenger(entry)) continue;
                entry.putBoolean("FacesFront", car.getTrainFacing() > 0.0d);
                list.add(entry);
            }
            CompoundTag saved = new CompoundTag();
            saved.put("Cars", list);
            trains.add(saved);
        }
        tag.put("Trains", trains);
        return tag;
    }

    private static TrainYard load(ServerLevel level, CompoundTag tag) {
        TrainYard yard = new TrainYard();
        ListTag trains = tag.getList("Trains", Tag.TAG_COMPOUND);
        for (int i = 0; i < trains.size(); i++) {
            CompoundTag saved = trains.getCompound(i);
            ListTag list = saved.getList("Cars", Tag.TAG_COMPOUND);

            List<TrainCar> train = new ArrayList<>();
            List<Boolean> noses = new ArrayList<>();
            for (int j = 0; j < list.size(); j++) {
                CompoundTag entry = list.getCompound(j);
                if (!(EntityType.loadEntityRecursive(entry, level, entity -> entity) instanceof TrainCar car)) continue;
                car.startAway();
                yard.cars.put(car.getUUID(), car);
                train.add(car);
                noses.add(entry.getBoolean("FacesFront"));
            }
            // (if one of them could not be read, the others are not next to each other any more)
            if (train.size() == list.size() && !train.isEmpty()) TrainCar.rejoin(train, noses);
        }
        return yard;
    }
}
