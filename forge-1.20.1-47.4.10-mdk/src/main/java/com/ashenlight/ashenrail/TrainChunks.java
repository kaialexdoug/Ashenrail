package com.ashenlight.ashenrail;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

// Keeps the chunks loaded that a train on a schedule stands in while it waits at a stop, so that what is there
// to load and unload it works when no player is near. (From stop to stop it needs none: see TrainYard.) Every
// train on a schedule has one of these. The game saves which chunks were kept, and loads them again with the
// world.
final class TrainChunks {
    // By world: what was kept when it was saved, by the locomotive that kept it. Each takes its own over. What
    // is left after a while belongs to a train that is not there any more, and is let go.
    private static final Map<ServerLevel, Map<UUID, LongSet>> SAVED = new WeakHashMap<>();
    private static final int GIVEN_UP_AFTER = 1200;

    private final LongSet kept = new LongOpenHashSet();

    // once, when the game starts
    static void register() {
        ForgeChunkManager.setForcedChunkLoadingCallback(AshenRail.MODID, (level, tickets) -> {
            Map<UUID, LongSet> saved = new HashMap<>();
            tickets.getEntityTickets().forEach((owner, chunks) -> saved.put(owner, new LongOpenHashSet(chunks.getFirst())));
            SAVED.put(level, saved);
        });
    }

    // owner: the locomotive's. wanted: every chunk that is to be loaded, and no other
    void keep(ServerLevel level, UUID owner, LongSet wanted) {
        Map<UUID, LongSet> saved = SAVED.get(level);
        LongSet own = saved == null ? null : saved.remove(owner);
        if (own != null) this.kept.addAll(own);

        for (long chunk : wanted) {
            if (this.kept.add(chunk)) force(level, owner, chunk, true);
        }
        this.kept.removeIf((long chunk) -> {
            if (wanted.contains(chunk)) return false;
            force(level, owner, chunk, false);
            return true;
        });
    }

    void letGo(ServerLevel level, UUID owner) {
        this.keep(level, owner, LongSet.of());
    }

    // every tick
    static void tick(ServerLevel level) {
        Map<UUID, LongSet> saved = SAVED.get(level);
        if (saved == null || level.getServer().getTickCount() < GIVEN_UP_AFTER) return;

        SAVED.remove(level);
        saved.forEach((owner, chunks) -> {
            for (long chunk : chunks) force(level, owner, chunk, false);
        });
    }

    private static void force(ServerLevel level, UUID owner, long chunk, boolean load) {
        ForgeChunkManager.forceChunk(level, AshenRail.MODID, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), load, false);
    }
}
