package com.ashenlight.ashenrail;

import com.mojang.logging.LogUtils;
import net.createmod.catnip.config.ui.ConfigScreen;
import net.createmod.catnip.config.ui.ConfigScreenList;
import net.createmod.catnip.config.ui.SubMenuConfigScreen;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

// With the Create mod installed, this mod's settings can also be opened from Create's own
// settings menu ("Access Configs of other Mods"), which shows every mod's settings in rows of
// its own making. Its row for a setting with a few fixed choices (the speed unit) is drawn
// in three pieces: a box behind each of the two arrows and a thin bar between them. Here
// those rows are swapped for CreateSwitchEntry, which draws one box.
//
// Create builds its rows every time one of its settings screens opens or is resized; right
// after that they are swapped. Only this mod's own settings are touched.
//
// This class and CreateSwitchEntry use Create's classes (they are in its Ponder library), so
// they are only loaded when that library is installed: see ClientModEvents.clientSetup.
public final class CreateSettingsLook {

    private CreateSettingsLook() {}

    // set when Create's screens turn out to be made differently from the ones this was written for
    private static boolean gaveUp = false;

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (gaveUp) return;
        try {
            // Create's settings screens keep the mod they are showing in ConfigScreen.modID
            if (!(event.getScreen() instanceof SubMenuConfigScreen) || !AshenRail.MODID.equals(ConfigScreen.modID)) return;
            for (GuiEventListener child : event.getListenersList()) {
                if (child instanceof ConfigScreenList list) CreateSwitchEntry.replaceSwitches(list.children());
            }
        } catch (LinkageError | RuntimeException problem) {
            // this only changes how a row looks: Create's own rows stay, and work
            gaveUp = true;
            LogUtils.getLogger().warn("AshenRail: leaving Create's settings rows as they are", problem);
        }
    }
}
