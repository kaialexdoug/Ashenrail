package com.ashenlight.ashenrail;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

// The words of a NoticeMessage, in red in the middle of the screen, right under the crosshair.
// A new one takes the place of the one before it.
public final class NoticeHud {

    private NoticeHud() {}

    public static final IGuiOverlay OVERLAY = NoticeHud::render;

    private static final int RED = 0xFF5555;   // the game's own red
    private static final int BELOW = 12;       // from the middle of the screen to the words

    // how long they stay, and how long before the end they begin to fade, in milliseconds
    private static final long STAYS = 2000L;
    private static final long FADES = 500L;

    private static Component text = null;
    private static long shownAt;

    static void receive(NoticeMessage message) {
        text = message.text;
        shownAt = Util.getMillis();
    }

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        if (text == null) return;
        long left = shownAt + STAYS - Util.getMillis();
        // (writing that is almost see-through is drawn solid by the game: it ends before that)
        int alpha = (int) Mth.clamp(left * 255L / FADES, 0L, 255L);
        if (alpha < 8) {
            text = null;
            return;
        }
        if (Minecraft.getInstance().options.hideGui) return;

        graphics.drawCenteredString(gui.getFont(), text, screenWidth / 2, screenHeight / 2 + BELOW, RED | (alpha << 24));
    }
}
