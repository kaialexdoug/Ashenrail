package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// What the mod does on the server every tick, apart from the trains themselves, and a few things
// that players do.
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

    // (Whoever rides one with a block of coal in hand does not place it on the ground beside the
    // track, if that is where they look: it goes into the tender as well, below.)
    @SubscribeEvent
    public static void onBlockClicked(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().getVehicle() instanceof SteamLocomotive locomotive && locomotive.getTenderBehind() != null
                && Tender.isCoal(event.getItemStack())) event.setUseItem(Event.Result.DENY);
    }

    // Whoever rides a steam locomotive and uses a bucket of water fills its boiler with it, instead
    // of pouring it out over the track, and whoever uses coal puts it into the tender behind.
    // (On both sides, as a click on the locomotive or the tender is.)
    @SubscribeEvent
    public static void onItemUsed(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity().getVehicle() instanceof SteamLocomotive locomotive)) return;

        InteractionResult filled = locomotive.fill(event.getEntity(), event.getHand());
        Tender tender = locomotive.getTenderBehind();
        if (filled == null && tender != null && Tender.isCoal(event.getItemStack())) filled = tender.fill(event.getEntity(), event.getHand());
        if (filled == null) return;
        event.setCancellationResult(filled);
        event.setCanceled(true);
    }

    // someone who joins is told where the tracks are, for their maps
    @SubscribeEvent
    public static void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) TrackMapSync.sendAll(player);
    }
}
