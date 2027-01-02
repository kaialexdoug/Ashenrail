package com.ashenlight.ashenrail;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Where the train assemblers of one dimension build their trains, for the players' maps (see MapMarks): the
// middle of each one's plates on the track. That of an assembler whose chunk is not loaded is known as well,
// and so this is saved with the world. Each assembler tells its place (see TrainAssemblerBlockEntity), and one
// that is not to be found any more is forgotten.
public class Assemblers extends SavedData {
    private static final String DATA_NAME = "ashenrail_assemblers";

    // how often the assemblers are looked for, in ticks
    private static final int CHECK_EVERY = 20;

    // for the place of each assembler, where its plates are
    private final Map<BlockPos, Vec3> plates = new LinkedHashMap<>();

    // whether the players have to be told
    private boolean changed = false;

    public static Assemblers get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Assemblers::load, Assemblers::new, DATA_NAME);
    }

    // where an assembler has its plates now: null if its track is gone
    public void put(BlockPos assembler, Vec3 middle) {
        Vec3 before = middle == null ? this.plates.remove(assembler) : this.plates.put(assembler.immutable(), middle);
        if (before != null ? !before.equals(middle) : middle != null) this.changed();
    }

    private void changed() {
        this.changed = true;
        this.setDirty();
    }

    // every tick (see ServerEvents)
    public void tick(ServerLevel level) {
        if (level.getGameTime() % CHECK_EVERY == 0
                && this.plates.keySet().removeIf(place -> level.isLoaded(place) && !level.getBlockState(place).is(AshenRail.TRAIN_ASSEMBLER.get()))) this.changed();
        if (!this.changed) return;
        this.changed = false;
        NetworkPacket.CHANNEL.send(PacketDistributor.ALL.noArg(), this.message(level));
    }

    private AssemblersMessage message(ServerLevel level) {
        return new AssemblersMessage(level.dimension().location(), List.copyOf(this.plates.values()));
    }

    // a player has joined: they are told the assemblers of every dimension that has any
    public static void sendAll(ServerPlayer player) {
        for (ServerLevel level : player.server.getAllLevels()) {
            Assemblers assemblers = get(level);
            if (!assemblers.plates.isEmpty()) NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), assemblers.message(level));
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        this.plates.forEach((place, middle) -> {
            CompoundTag one = new CompoundTag();
            one.putLong("Assembler", place.asLong());
            one.putDouble("X", middle.x);
            one.putDouble("Y", middle.y);
            one.putDouble("Z", middle.z);
            list.add(one);
        });
        tag.put("Assemblers", list);
        return tag;
    }

    private static Assemblers load(CompoundTag tag) {
        Assemblers assemblers = new Assemblers();
        ListTag list = tag.getList("Assemblers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag one = list.getCompound(i);
            assemblers.plates.put(BlockPos.of(one.getLong("Assembler")), new Vec3(one.getDouble("X"), one.getDouble("Y"), one.getDouble("Z")));
        }
        return assemblers;
    }
}
