package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// Cars are solid to the player whose game this is (see CarCollision). Client only.
//
// A player is moved by their own game, so it is that game which keeps them out of the cars:
// once a tick, after everything has moved, the player - or the horse or boat they are
// steering - is moved out of any car they have got into.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class ClientCarCollision {

    private ClientCarCollision() {}

    // Someone who gets off a car is standing in it: the game puts them down over the middle
    // of it, on top, and they drop into it. They are not thrown out of it - on a bridge that
    // would be off the bridge - but left to walk out, and it is solid to them from then on.
    private static boolean wasRiding = false;
    private static boolean walkingOut = false;
    // (they are given this long to come down into the car, in ticks: until then they are
    // not in it yet, which is not the same as having walked out of it)
    private static final int COMING_DOWN_TICKS = 20;
    private static int comingDown = 0;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused()) return;

        Entity mover = player.getRootVehicle();
        if (mover instanceof TrainCar) {
            wasRiding = true;
            walkingOut = false;
            return;
        }
        if (wasRiding) {
            wasRiding = false;
            walkingOut = true;
            comingDown = COMING_DOWN_TICKS;
        }

        if (player.isSpectator() || mover.noPhysics) return;
        // (what they are riding but not steering is the server's to move)
        if (mover != player && !mover.isControlledByLocalInstance()) return;

        boolean inACar = CarCollision.keepOut(mover, !walkingOut);
        if (comingDown > 0) comingDown--;
        else if (!inACar) walkingOut = false;
    }
}
