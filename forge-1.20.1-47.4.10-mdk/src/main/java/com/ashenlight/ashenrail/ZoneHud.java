package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

// What the driver of a train is told about the plates of a train assembler, or of a station, ahead (see
// ZoneStop): how far they are, in yellow while the train can still stop on them, and in red when it is too
// fast for that.
public final class ZoneHud {

    private ZoneHud() {}

    public static final IGuiOverlay OVERLAY = ZoneHud::render;

    // the game's own yellow and red
    private static final int YELLOW = 0xFFFFFF55, RED = 0xFFFF5555;
    // from the middle of the screen to the words: below those of NoticeHud
    private static final int BELOW = 30;

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        if (!(mc.player.getVehicle() instanceof TrainCar car) || !car.isDriver(mc.player)) return;

        byte notice = car.getZoneNotice();
        if (notice == ZoneStop.NONE) return;

        ClientConfig.DistanceUnit unit = ClientConfig.DISTANCE_UNIT.get();
        int distance = (int) Math.round(car.getZoneDistance() * unit.perMeter);
        String distanceIn = unit.id + (distance == 1 ? ".one" : "");
        Component station = car.getZoneStation(), says;
        if (station.getString().isEmpty()) {
            says = notice == ZoneStop.OCCUPIED ? Component.translatable("hud.ashenrail.zone.occupied")
                    : Component.translatable("hud.ashenrail.zone." + distanceIn, distance);
        } else {
            says = notice == ZoneStop.OCCUPIED ? Component.translatable("hud.ashenrail.station.occupied", station)
                    : Component.translatable("hud.ashenrail.station." + distanceIn, station, distance);
        }
        graphics.drawCenteredString(gui.getFont(), says, screenWidth / 2, screenHeight / 2 + BELOW, notice == ZoneStop.IN_REACH ? YELLOW : RED);
    }
}
