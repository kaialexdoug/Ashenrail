package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

// What the mod does on the server every tick, apart from the trains themselves, and a few things
// that players do.
@Mod.EventBusSubscriber(modid = AshenRail.MODID)
public class ServerEvents {
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;

        TrackGraph graph = TrackGraph.get(level);
        if (graph == null) return;

        // track in the chunks that have just been loaded, if the graph does not know it
        graph.takeInNewChunks(level);

        // the switch levers at junctions follow the tracks
        graph.settleLevers(level);

        // and so do the lines on the players' maps
        TrackMapSync.tick(level, graph);

        // stations go with the track they are on
        Stations.get(level).tick(level, graph);

        // the train assemblers on the maps
        Assemblers.get(level).tick(level);

        // the trains, where the world does not move them on itself
        TrainYard.get(level).tick(level);
        TrainChunks.tick(level);
    }

    // (nobody gets anything back for what they break in creative mode: see Stations)
    @SubscribeEvent
    public static void onBlockBroken(BlockEvent.BreakEvent event) {
        boolean track = event.getState().getBlock() instanceof TrackBlock || event.getState().getBlock() instanceof TrackFillerBlock;
        if (track && event.getPlayer().isCreative() && event.getLevel() instanceof ServerLevel level) Stations.get(level).brokenFreely(level);
    }

    // (Ballast used to come in crates. What is left of those in a world is ballast now.)
    @SubscribeEvent
    public static void onMissingMappings(MissingMappingsEvent event) {
        for (MissingMappingsEvent.Mapping<Block> gone : event.getMappings(ForgeRegistries.Keys.BLOCKS, AshenRail.MODID)) {
            if (gone.getKey().getPath().equals("track_ballast_crate")) gone.remap(AshenRail.RAILROAD_BALLAST.get());
        }
        for (MissingMappingsEvent.Mapping<Item> gone : event.getMappings(ForgeRegistries.Keys.ITEMS, AshenRail.MODID)) {
            if (gone.getKey().getPath().equals("track_ballast_crate")) gone.remap(AshenRail.RAILROAD_BALLAST_ITEM.get());
        }
    }

    @SubscribeEvent
    public static void onChunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;

        TrackGraph graph = TrackGraph.get(level);
        if (graph != null) graph.chunkLoaded(chunk);
    }

    // (Whoever rides one with a block of coal in hand does not place it on the ground beside the
    // track, if that is where they look: it goes into the tender as well, below.)
    @SubscribeEvent
    public static void onBlockClicked(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().getVehicle() instanceof SteamLocomotive locomotive && locomotive.getTenderBehind() != null
                && Tender.isCoal(event.getItemStack())) event.setUseItem(Event.Result.DENY);
    }

    // Whoever rides a steam locomotive and uses a bucket of water fills its boiler with it, instead
    // of pouring it out over the track, and whoever uses coal puts it into the tender behind. The
    // same goes for a bucket of oil in a diesel locomotive.
    // (On both sides, as a click on the locomotive or the tender is.)
    @SubscribeEvent
    public static void onItemUsed(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity().getVehicle() instanceof TrainCar car) || !car.isLocomotive()) return;

        InteractionResult filled = car.fill(event.getEntity(), event.getHand());
        if (filled == null && car instanceof SteamLocomotive locomotive) {
            Tender tender = locomotive.getTenderBehind();
            if (tender != null && Tender.isCoal(event.getItemStack())) filled = tender.fill(event.getEntity(), event.getHand());
        }
        if (filled == null) return;
        event.setCancellationResult(filled);
        event.setCanceled(true);
    }

    // And it is still their own locomotive that is filled if the game takes it for a click on a car:
    // in a cab their eyes are inside the box that the game gives the locomotive, and on a diagonal
    // track often inside that of the next car as well, wherever they look. (Nor does a click with the
    // bucket move them to a seat in the next car. But one on a next car without seats, like a tender,
    // is for that car.)
    @SubscribeEvent
    public static void onCarClicked(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getEntity().getVehicle() instanceof TrainCar car) || !car.isLocomotive()) return;
        if (!(event.getTarget() instanceof TrainCar clicked)) return;
        boolean meansOwn = clicked == car || clicked.getBoundingBox().contains(event.getEntity().getEyePosition())
                || (car.isCoupledTo(clicked) && clicked.getSeatCount() > 0);
        if (!meansOwn) return;

        InteractionResult filled = car.fill(event.getEntity(), event.getHand());
        if (filled == null) return;
        event.setCancellationResult(filled);
        event.setCanceled(true);
    }

    // someone who joins is told where the tracks and the assemblers are, for their maps, and the stations
    @SubscribeEvent
    public static void onPlayerJoined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TrackMapSync.sendAll(player);
        Stations.sendAll(player);
        Assemblers.sendAll(player);
    }
}
