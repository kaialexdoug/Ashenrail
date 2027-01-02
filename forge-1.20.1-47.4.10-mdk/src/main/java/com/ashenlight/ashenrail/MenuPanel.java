package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

// The panels of the menus that hold none of the player's things, drawn to look like the game's own, in any
// size. (The others have pictures: see model_tools/SteamMenuTexture.java and TrainAssemblerBuilder.java.)
final class MenuPanel {
    static final int WRITING = 0x404040, FAINT = 0x707070, WARNING = 0xB02020;

    private static final int OUTLINE = 0xFF000000, FACE = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, SHADE = 0xFF555555, DARK = 0xFF373737;

    private MenuPanel() {}

    // a black outline with its corners off, light at the top left and dark at the bottom right
    static void window(GuiGraphics graphics, int x, int y, int width, int height) {
        int right = x + width, bottom = y + height;
        graphics.fill(x + 2, y, right - 2, bottom, OUTLINE);
        graphics.fill(x, y + 2, right, bottom - 2, OUTLINE);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, OUTLINE);
        graphics.fill(x + 2, y + 1, right - 3, y + 3, LIGHT);
        graphics.fill(x + 1, y + 2, x + 3, bottom - 3, LIGHT);
        graphics.fill(x + 3, bottom - 3, right - 2, bottom - 1, SHADE);
        graphics.fill(right - 3, y + 3, right - 1, bottom - 2, SHADE);
        graphics.fill(x + 3, y + 3, right - 3, bottom - 3, FACE);
        graphics.fill(x + 3, y + 3, x + 4, y + 4, LIGHT);
        graphics.fill(right - 4, bottom - 4, right - 3, bottom - 3, SHADE);
        graphics.fill(x + 2, bottom - 3, x + 3, bottom - 2, FACE);
        graphics.fill(right - 3, y + 2, right - 2, y + 3, FACE);
    }

    // something let into the panel: dark at the top left, light at the bottom right
    static void sunk(GuiGraphics graphics, int x, int y, int width, int height, int colour) {
        graphics.fill(x, y, x + width, y + height, colour);
        graphics.fill(x, y, x + width - 1, y + 1, DARK);
        graphics.fill(x, y, x + 1, y + height - 1, DARK);
        graphics.fill(x + 1, y + height - 1, x + width, y + height, LIGHT);
        graphics.fill(x + width - 1, y + 1, x + width, y + height, LIGHT);
    }

    // A box to tick, with its words beside it.
    static final class TickBox extends AbstractButton {
        private static final int SIZE = 12;
        private final Runnable pressed;
        boolean ticked;

        TickBox(int x, int y, Component says, boolean ticked, Runnable pressed) {
            super(x, y, SIZE + 5 + Minecraft.getInstance().font.width(says), SIZE, says);
            this.ticked = ticked;
            this.pressed = pressed;
        }

        @Override
        public void onPress() {
            this.ticked = !this.ticked;
            this.pressed.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            int x = this.getX(), y = this.getY();
            sunk(graphics, x, y, SIZE, SIZE, this.isHoveredOrFocused() ? 0xFFA9B6D6 : 0xFF8B8B8B);
            if (this.ticked) {
                // (a tick: down to the right, and up again, each step two pixels high)
                for (int i = 0; i < 3; i++) graphics.fill(x + 3 + i, y + 5 + i, x + 4 + i, y + 7 + i, 0xFFFFFFFF);
                for (int i = 0; i < 4; i++) graphics.fill(x + 6 + i - 1, y + 7 - i, x + 7 + i - 1, y + 9 - i, 0xFFFFFFFF);
            }
            graphics.drawString(Minecraft.getInstance().font, this.getMessage(), x + SIZE + 5, y + 2, WRITING, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
