package com.ashenlight.ashenrail;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// What the mod does on the server every tick, apart from the trains themselves.
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public class ServerEvents {
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;

        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return;

        // the switch levers at junctions follow the tracks
        graph.settleLevers(level);

        // and so do the lines on the players' maps
        TrackMapSync.tick(level, graph);
    }

    // someone who joins is told where the tracks are, for their maps
    @SubscribeEvent
    public static void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TrackMapSync.sendAll(player);
    }
}
