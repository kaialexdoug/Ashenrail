package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// The stations as a player's game knows them (the server tells it: see Stations), and the clicks on their
// plates: a right click opens the station's menu, a left click knocks the plate off the track.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class ClientStations {
    private static final Map<ResourceLocation, List<Station>> ALL = new HashMap<>();

    // the plate of a station that is being named, which only this player sees; and for how many ticks it stays
    // after they have saved it, if the server does not tell of the station before
    private static Station draft = null;
    private static int draftLeft = -1;
    private static final int DRAFT_STAYS = 40;

    // how far from the middle of a plate a click still is on it, in blocks: as far as the rails
    private static final double REACH = 6.0d / 16.0d;

    // whether the key for attacking was down a tick ago, and whether it has knocked a plate off since it was
    // pressed: then it does nothing to the track under that until it has been let go
    private static boolean attackHeld = false, knockedOff = false;

    private ClientStations() {}

    static void receive(StationsMessage message) {
        ALL.put(message.dimension(), message.stations());
        if (draftLeft >= 0) draft = null;
    }

    static List<Station> of(ResourceKey<Level> dimension) {
        return dimension == null ? List.of() : ALL.getOrDefault(dimension.location(), List.of());
    }

    // the stations of the dimension that the player is in
    static List<Station> here() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? List.of() : of(minecraft.level.dimension());
    }

    static Station draft() {
        return draft;
    }

    static void prompt(StationPrompt prompt) {
        draft = prompt.station();
        draftLeft = -1;
        Minecraft.getInstance().setScreen(new StationScreen(prompt.station(), true));
    }

    // the player has saved the station that they were naming, or not
    static void endDraft(boolean saved) {
        if (saved) draftLeft = DRAFT_STAYS;
        else draft = null;
    }

    // the station whose plate the player looks at, if it is in reach
    static Station pointedAt() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return null;
        Block block = minecraft.level.getBlockState(hit.getBlockPos()).getBlock();
        if (!(block instanceof TrackBlock) && !(block instanceof TrackFillerBlock)) return null;

        for (Station station : here()) {
            Vec3 from = hit.getLocation().subtract(station.place()), along = station.along();
            if (Math.abs(from.y) < 0.4d && Math.abs(from.x * along.x + from.z * along.z) < REACH
                    && Math.abs(from.x * along.z - from.z * along.x) < REACH) return station;
        }
        return null;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.player.mayBuild()) return;

        if (event.isAttack()) {
            // (someone who is breaking blocks along a track, with the key held down, breaks the track)
            Station station = knockedOff || attackHeld ? null : pointedAt();
            if (station != null) {
                knockedOff = true;
                NetworkPacket.CHANNEL.sendToServer(new StationRequest(StationRequest.What.REMOVE, station));
                minecraft.player.swing(InteractionHand.MAIN_HAND);
            }
            if (knockedOff) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        } else if (event.isUseItem() && !minecraft.player.isSecondaryUseActive()) {
            Station station = pointedAt();
            if (station == null) return;
            event.setCanceled(true);
            minecraft.setScreen(new StationScreen(station, false));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        attackHeld = Minecraft.getInstance().options.keyAttack.isDown();
        if (!attackHeld) knockedOff = false;
        if (draft != null && draftLeft >= 0 && draftLeft-- == 0) draft = null;
    }

    @SubscribeEvent
    public static void onLeavingWorld(ClientPlayerNetworkEvent.LoggingOut event) {
        ALL.clear();
        draft = null;
    }
}
