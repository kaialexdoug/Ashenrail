package com.ashenlight.ashenrail;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import com.ashenlight.ashenrail.traincarvariants.DieselLocomotive;
import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.xaero.XaeroMaps;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static com.ashenlight.ashenrail.ClientModEvents.HORN_KEY;
import static com.ashenlight.ashenrail.ClientModEvents.MENU_KEY;
import static com.ashenlight.ashenrail.ClientModEvents.POWER_KEY;
import static com.ashenlight.ashenrail.ClientModEvents.REVERSE_KEY;

@Mod.EventBusSubscriber(
        modid = AshenRail.MODID,
        bus = Mod.EventBusSubscriber.Bus.FORGE,
        value = Dist.CLIENT
)
public class ClientInputEvents {
    // The driving lever. The forward key moves it up a step and the back key moves it down a
    // step. A tap is one step; a key that is held down keeps stepping, after a short wait.
    private static final int HOLD_DELAY = 10;   // ticks before a held key starts to repeat
    private static final int HOLD_EVERY = 6;    // ticks between its steps after that

    // how long each of the two keys has been held, in ticks. -1: it was already down when the
    // player sat down to drive, and does nothing until it has been let go.
    private static final int[] held = new int[2];

    // whether the server has been told that this player is holding the horn key
    private static boolean hornSent = false;

    // whether the power key was down a tick ago
    private static boolean powerHeld = false;

    // what the server has been told this player is steering: -1 left, 0 straight on, 1 right
    private static int steerSent = 0;

    // whether the server has been told that this player is holding the key that stops the train on the
    // plates of a train assembler
    private static boolean stopSent = false;

    // what the player is steering the locomotive they drive: -1 left, 0 straight on, 1 right
    public static int steering() {
        return steerSent;
    }

    // the lines of the tracks on the maps are a world's: they go when the player leaves it
    @SubscribeEvent
    public static void onLeavingWorld(ClientPlayerNetworkEvent.LoggingOut event) {
        TrackMapLines.clear();
        TrainMapBoxes.clear();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            if (REVERSE_KEY.consumeClick()) {
                NetworkPacket.CHANNEL.sendToServer(new ReverseRequest());
            }

            Minecraft mc = Minecraft.getInstance();

            // the tracks and the trains are drawn on Xaero's maps, when those are installed
            XaeroMaps.tick();

            // the train menu opens for anyone riding a train (presses made on foot are not
            // saved up for the next ride)
            boolean menu = false;
            while (MENU_KEY.consumeClick()) menu = true;
            if (menu && mc.screen == null && mc.player != null && mc.player.getVehicle() instanceof TrainCar ridden) {
                // (the steam locomotive's holds its fuel, and is for the server to open)
                if (ridden instanceof SteamLocomotive) NetworkPacket.CHANNEL.sendToServer(new TrainMenuRequest());
                else if (ridden instanceof DieselLocomotive diesel) mc.setScreen(new DieselLocomotiveScreen(diesel));
                else mc.setScreen(new TrainMenuScreen(ridden));
            }

            boolean driving = mc.player != null && mc.screen == null && !mc.isPaused()
                    && mc.player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(mc.player);

            // The power key throws the switch of the locomotive being driven, once for each
            // time it is pressed, however long it is held. (It is watched by whether it is
            // down, like the horn: that works for a key that another control shares.) In a car
            // that has no power switch but has lights inside - a passenger car - the same key
            // is the light switch, for anyone riding it.
            boolean power = POWER_KEY.isDown();
            if (power && !powerHeld) {
                if (driving) {
                    NetworkPacket.CHANNEL.sendToServer(new PowerRequest());
                } else if (mc.player != null && mc.screen == null && !mc.isPaused()
                        && mc.player.getVehicle() instanceof TrainCar lit && !lit.isLocomotive() && lit.hasInteriorLights()) {
                    NetworkPacket.CHANNEL.sendToServer(LightRequest.thrownOver());
                }
            }
            powerHeld = power;

            int steps = steps(mc.options.keyUp, 0, driving) - steps(mc.options.keyDown, 1, driving);
            if (steps != 0) {
                NetworkPacket.CHANNEL.sendToServer(new LeverRequest(steps));
            }

            // The steering. Where the track divides, the train goes left while the key for
            // walking left is held and right while the key for walking right is; with neither
            // (or both) it goes straight on. The server is told whenever that changes.
            int steer = !driving ? 0 : (mc.options.keyLeft.isDown() ? -1 : 0) + (mc.options.keyRight.isDown() ? 1 : 0);
            if (steer != steerSent) {
                steerSent = steer;
                if (mc.getConnection() != null) {
                    NetworkPacket.CHANNEL.sendToServer(new SteerRequest(steer));
                }
            }

            // While the key for jumping is held, the train stops by itself on the plates of a train
            // assembler ahead, if there are any (see ZoneStop).
            boolean stop = driving && mc.options.keyJump.isDown();
            if (stop != stopSent) {
                stopSent = stop;
                if (mc.getConnection() != null) {
                    NetworkPacket.CHANNEL.sendToServer(new ZoneStopRequest(stop));
                }
            }

            // The horn sounds for as long as its key is held by someone riding a locomotive
            // that is switched on. The server is told when that starts and when it stops -
            // which is also when the rider gets off, or opens a screen, or the locomotive is
            // switched off, with the key still down.
            boolean horn = mc.player != null && mc.screen == null && HORN_KEY.isDown()
                    && mc.player.getVehicle() instanceof TrainCar ridden && ridden.getHornSound() != null && ridden.isPowered();
            if (horn != hornSent) {
                hornSent = horn;
                if (mc.getConnection() != null) {
                    NetworkPacket.CHANNEL.sendToServer(new HornRequest(horn));
                }
            }
        }
    }

    // How many steps (0 or 1) a key asks for this tick. This runs every tick, driving or not,
    // so that presses made on foot are not saved up for the next time the player drives.
    private static int steps(KeyMapping key, int slot, boolean driving) {
        // Minecraft counts a press for every time the key goes down - and also for every time
        // the keyboard repeats a key that is being held, which must not move the lever.
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;

        if (!key.isDown()) {
            // pressed and let go again within one tick: still a tap
            boolean tapped = pressed && held[slot] == 0;
            held[slot] = 0;
            return driving && tapped ? 1 : 0;
        }

        if (!driving || held[slot] < 0) {
            held[slot] = -1;
            return 0;
        }

        held[slot]++;
        if (held[slot] == 1) return 1;
        return held[slot] > HOLD_DELAY && (held[slot] - HOLD_DELAY) % HOLD_EVERY == 0 ? 1 : 0;
    }
}
