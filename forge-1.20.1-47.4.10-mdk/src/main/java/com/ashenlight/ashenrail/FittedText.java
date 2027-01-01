package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

// Writing in a menu that has to fit into some room, like a name that anyone can make as long as they
// like: what is too long is written smaller.
final class FittedText {

    private FittedText() {}

    // Writes something no wider than `room`, from x on or with its middle there. Where that is not much
    // smaller, it gets smaller by whole pixels of the screen, so that it stays sharp.
    static void draw(GuiGraphics graphics, Font font, Component text, int x, int y, int room, boolean centred, int colour) {
        int width = font.width(text);
        float scale = Math.min(1.0f, room / (float) Math.max(1, width)), pixels = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float sharp = Mth.floor(scale * pixels) / pixels;
        if (sharp >= scale * 0.8f) scale = sharp;

        graphics.pose().pushPose();
        graphics.pose().translate(x, y + font.lineHeight * (1.0f - scale) / 2.0f, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
        graphics.drawString(font, text, centred ? -width / 2 : 0, 0, colour, false);
        graphics.pose().popPose();
    }
}
