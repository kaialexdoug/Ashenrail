package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// Tells the players' games where the train cars are, so that their maps can draw them (see
// TrainMapBoxes). A player's own game only knows the cars near that player, and the server itself
// only the ones in chunks that are loaded. So where each car was last is written down here, and
// saved with the world: a car in a chunk that is not loaded stands still, and is still there.
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public class TrainMapSync extends SavedData {
    private static final String DATA_NAME = "ashenrail_train_map";

    // cars that have moved are sent this often, in ticks
    public static final int EVERY = 2;
    // and this often it is looked whether every car that is written down is still there
    private static final int LOOK_EVERY = 100;

    // one message carries this many cars at most
    private static final int CARS_A_MESSAGE = 500;

    // a car that has moved less than this, in blocks, or turned less than this, in degrees, since
    // it was last sent has not moved
    private static final float MOVED = 1.0f / 32.0f;
    private static final float TURNED = 0.5f;

    private final Map<UUID, TrainMapMessage.Car> cars = new HashMap<>();
    // what has changed since the last message
    private final Set<UUID> changed = new HashSet<>();
    private final Set<UUID> gone = new HashSet<>();

    public static TrainMapSync get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TrainMapSync::load, TrainMapSync::new, DATA_NAME);
    }

    // ---- what is written down ----------------------------------------------------------------

    // every car calls this at the end of every tick, on the server
    public static void seen(TrainCar car) {
        if (!(car.level() instanceof ServerLevel level) || car.isRemoved() && !car.isAway()) return;

        TrainMapSync map = get(level);
        float x = (float) car.getX(), z = (float) car.getZ(), yaw = car.getYRot();
        byte color = (byte) (car.getMapColor() == null ? -1 : car.getMapColor().getId());

        TrainMapMessage.Car known = map.cars.get(car.getUUID());
        String train = car.getTrainName();
        if (known != null && known.entity() == car.getId() && known.color() == color && known.train().equals(train) && Math.abs(known.x() - x) < MOVED
                && Math.abs(known.z() - z) < MOVED && Math.abs(known.yaw() - yaw) < TURNED) return;

        map.cars.put(car.getUUID(), new TrainMapMessage.Car(car.getUUID(), car.getId(), x, z, yaw,
                (float) car.getCarLength(), (float) car.getCarWidth(), color, train));
        map.changed.add(car.getUUID());
        map.gone.remove(car.getUUID());
        map.setDirty();
    }

    private void forget(UUID id) {
        if (this.cars.remove(id) == null) return;
        this.changed.remove(id);
        this.gone.add(id);
        this.setDirty();
    }

    // A car that was broken is gone. One whose chunk is no longer loaded is not. (Someone who
    // leaves the game in a car takes it with them, and brings it back.)
    @SubscribeEvent
    public static void onEntityLeft(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof TrainCar car) || !(event.getLevel() instanceof ServerLevel level)) return;

        Entity.RemovalReason reason = car.getRemovalReason();
        if (reason != null && reason != Entity.RemovalReason.UNLOADED_TO_CHUNK) get(level).forget(car.getUUID());
    }

    // everything that is written down
    Collection<TrainMapMessage.Car> known() {
        return this.cars.values();
    }

    // A car that is written down where everything is loaded, and is not there, was lost some other
    // way - with a chunk that was deleted or put back from a backup, say.
    private void lookForLostCars(ServerLevel level) {
        TrainYard yard = TrainYard.get(level);
        List<UUID> lost = new ArrayList<>();
        for (TrainMapMessage.Car car : this.cars.values()) {
            if (yard.knows(car.id())) continue;
            if (level.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(car.x(), 0.0d, car.z())))) lost.add(car.id());
        }
        lost.forEach(this::forget);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (TrainMapMessage.Car car : this.cars.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", car.id());
            entry.putFloat("X", car.x());
            entry.putFloat("Z", car.z());
            entry.putFloat("Yaw", car.yaw());
            entry.putFloat("Length", car.length());
            entry.putFloat("Width", car.width());
            entry.putByte("Color", car.color());
            if (!car.train().isEmpty()) entry.putString("Train", car.train());
            list.add(entry);
        }
        tag.put("Cars", list);
        return tag;
    }

    private static TrainMapSync load(CompoundTag tag) {
        TrainMapSync map = new TrainMapSync();
        ListTag list = tag.getList("Cars", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Id")) continue;
            UUID id = entry.getUUID("Id");
            map.cars.put(id, new TrainMapMessage.Car(id, -1, entry.getFloat("X"), entry.getFloat("Z"), entry.getFloat("Yaw"),
                    entry.getFloat("Length"), entry.getFloat("Width"), entry.getByte("Color"), TrainCar.fittingName(entry.getString("Train"))));
        }
        return map;
    }

    // ---- telling the players -------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % EVERY != 0) return;

        TrainMapSync map = get(level);
        if (level.getGameTime() % LOOK_EVERY == 0) map.lookForLostCars(level);
        if (map.changed.isEmpty() && map.gone.isEmpty()) return;

        List<TrainMapMessage.Car> moved = new ArrayList<>(map.changed.size());
        for (UUID id : map.changed) moved.add(map.cars.get(id));
        map.send(PacketDistributor.ALL.noArg(), level, false, moved, new ArrayList<>(map.gone));
        map.changed.clear();
        map.gone.clear();
    }

    // someone who joins is told all of them, in every dimension
    @SubscribeEvent
    public static void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        for (ServerLevel level : player.server.getAllLevels()) {
            TrainMapSync map = get(level);
            if (!map.cars.isEmpty()) {
                map.send(PacketDistributor.PLAYER.with(() -> player), level, true, new ArrayList<>(map.cars.values()), List.of());
            }
        }
    }

    private void send(PacketDistributor.PacketTarget to, ServerLevel level, boolean all, List<TrainMapMessage.Car> cars, List<UUID> gone) {
        int from = 0;
        do {
            int until = Math.min(cars.size(), from + CARS_A_MESSAGE);
            NetworkPacket.CHANNEL.send(to, new TrainMapMessage(level.dimension().location(), all && from == 0,
                    cars.subList(from, until), from == 0 ? gone : List.of()));
            from = until;
        } while (from < cars.size());
    }
}
