package com.ashenlight.ashenrail.xaero;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

// Draws the tracks on Xaero's World Map and on Xaero's Minimap, when they are installed: both
// let other mods add things to draw on their maps. AshenRail does not need either of them.
//
// Only this class is used from the rest of the mod. The two others in this package are built on
// classes of those mods, and are only touched once the mod they belong to is known to be there.
// If anything about a map turns out other than expected - a newer version of it, say - the
// tracks are left off that map, and the game goes on as it was.
public final class XaeroMaps {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static boolean looked;
    private static boolean worldMap;
    private static boolean minimap;
    private static boolean radar = true;

    // every tick of the client (see ClientInputEvents). The maps make the lists that things to
    // draw are added to when they first need them, and may make them again: so this looks each
    // tick, which costs next to nothing.
    public static void tick() {
        if (!looked) {
            looked = true;
            worldMap = ModList.get().isLoaded("xaeroworldmap");
            minimap = ModList.get().isLoaded("xaerominimap") || ModList.get().isLoaded("xaerobetterpvp");
        }

        if (worldMap) {
            try {
                WorldMapTracks.attach();
            } catch (Throwable problem) {
                worldMap = false;
                LOGGER.warn("AshenRail: the tracks will not be drawn on Xaero's World Map", problem);
            }
        }
        if (minimap) {
            try {
                MinimapTracks.attach();
            } catch (Throwable problem) {
                minimap = false;
                LOGGER.warn("AshenRail: the tracks will not be drawn on Xaero's Minimap", problem);
            }
        }
    }

    // Before the cars are drawn on either map: the minimap's radar puts a dot on everything that
    // is near the player, on both maps, and would put one on top of every car's box.
    static void takeCarsOffTheRadar() {
        if (!minimap || !radar) return;
        try {
            MinimapTracks.takeCarsOffTheRadar();
        } catch (Throwable problem) {
            radar = false;
            LOGGER.warn("AshenRail: the train cars stay on the radar of Xaero's Minimap", problem);
        }
    }

    // something went wrong while drawing: that map is left alone from now on
    static void gaveUp(String map, Throwable problem) {
        LOGGER.warn("AshenRail: the tracks are no longer drawn on " + map, problem);
    }

    private XaeroMaps() {
    }
}
