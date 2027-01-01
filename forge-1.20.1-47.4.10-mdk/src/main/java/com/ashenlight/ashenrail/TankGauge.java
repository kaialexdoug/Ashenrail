package com.ashenlight.ashenrail;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.List;
import java.util.Locale;

// The tank in the train menus of the steam and the diesel locomotive: as much of a liquid as there
// is, and lines to measure it by, one for every bucket, and a short one between. Its back is part of
// the picture of the panel, and its rim, with the lines, is beside the panel on the same picture
// (model_tools/SteamMenuTexture.java makes both). Client only.
final class TankGauge {
    static final int WIDTH = 56, HEIGHT = 70;
    private static final int RIM_U = 176, RIM_V = 0;
    // (the liquid stands this far inside the tank; it is 60 pixels high: for six buckets of 20 units,
    // half a pixel for a unit)
    private static final int GLASS = 4, FULL_HEIGHT = 60, BOTTOM = HEIGHT - 5;

    private TankGauge() {}

    // draws the tank with its top left corner at x, y. `colour` is what the liquid's picture is
    // coloured with, and `surface` the line along the top of it, a little lighter.
    static void draw(GuiGraphics graphics, ResourceLocation panel, int x, int y, int units, int room, ResourceLocation liquid, int colour, int surface) {
        int high = Mth.ceil(units * FULL_HEIGHT / (float) room);
        if (high > 0) drawLiquid(graphics, x + GLASS, y + BOTTOM - high, WIDTH - 2 * GLASS, high, liquid, colour, surface);
        graphics.blit(panel, x, y, RIM_U, RIM_V, WIDTH, HEIGHT);
    }

    // the game's picture of the liquid, laid side by side from the bottom left corner up, and cut off
    // at the edges
    private static void drawLiquid(GuiGraphics graphics, int x, int y, int width, int height, ResourceLocation liquid, int colour, int surface) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(liquid);
        float red = (colour >> 16 & 255) / 255.0f, green = (colour >> 8 & 255) / 255.0f, blue = (colour & 255) / 255.0f;
        graphics.enableScissor(x, y, x + width, y + height);
        for (int up = 16; up < height + 16; up += 16) {
            for (int along = 0; along < width; along += 16) {
                graphics.blit(x + along, y + height - up, 0, 16, 16, sprite, red, green, blue, 1.0f);
            }
        }
        graphics.disableScissor();
        graphics.fill(x, y, x + width, y + 1, surface);
    }

    // what is written beside the pointer over it: how much there is, in units and in buckets. `name`
    // is the line for the liquid, with places for the two numbers.
    static List<Component> amount(String name, int units, int room, int unitsInBucket) {
        String buckets = String.format(Locale.ROOT, "%.1f", units / (double) unitsInBucket);
        return List.of(Component.translatable(name, units, room),
                Component.translatable("gui.ashenrail.train_menu.buckets", buckets, room / unitsInBucket).withStyle(ChatFormatting.GRAY));
    }
}
