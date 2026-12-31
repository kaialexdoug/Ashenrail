package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

// The steering arrows above the hotbar, shown to whoever is driving a locomotive: one pointing
// left and one pointing right. They are white, and faint until the driver steers; the one for
// the way being steered (see ClientInputEvents) is then bright, and a little larger. Drawn with
// plain rectangles, like the driving lever, so they need no texture.
public final class SteerHud {

    private SteerHud() {}

    public static final IGuiOverlay OVERLAY = SteerHud::render;

    // sizes, in GUI pixels. An arrow is a triangle with a shaft: this is how far the triangle
    // reaches above and below its middle row, and everything else follows from it.
    private static final int SIZE = 4;          // 9 high, 11 long
    private static final int SIZE_LIT = 5;      // 11 high, 13 long
    private static final int APART = 12;        // from the middle of the screen to the middle of an arrow
    private static final int HOTBAR = 22;       // how high the hotbar is
    private static final int ABOVE = 2;         // from the hotbar to the larger arrow
    private static final int ROW = 9;           // how high a row of hearts is

    private static final int WHITE = 0xFFFFFF;
    private static final int RIM = 0x000000;
    private static final int FAINT = 0x80 << 24;    // how solid an arrow is while it is not lit
    private static final int SOLID = 0xFF << 24;

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.gameMode == null) return;
        if (!(mc.player.getVehicle() instanceof TrainCar car) || !car.isDriver(mc.player)) return;

        // Straight above the hotbar - or, when the hearts and the rest are there, in the first
        // free row above those. (The game keeps a row for armour above the hearts even when
        // none is worn; that one is free then.)
        int taken = Math.max(gui.leftHeight - (mc.player.getArmorValue() > 0 ? 0 : ROW + 1), gui.rightHeight);
        int middleY = mc.gameMode.canHurtPlayer()
                ? screenHeight - taken + ROW / 2 - 1
                : screenHeight - HOTBAR - ABOVE - SIZE_LIT - 1;

        int steer = ClientInputEvents.steering();
        arrow(graphics, screenWidth / 2 - APART, middleY, -1, steer < 0);
        arrow(graphics, screenWidth / 2 + APART, middleY, 1, steer > 0);
    }

    // One arrow, around the spot given. It is drawn a row at a time: the white, and a black rim
    // a pixel wide all round it, so that it shows on any background. (The rim is round the
    // white and not under it: a faint arrow is see-through, and would come out grey.)
    private static void arrow(GuiGraphics graphics, int middleX, int middleY, int pointing, boolean lit) {
        int size = lit ? SIZE_LIT : SIZE;
        int solid = lit ? SOLID : FAINT;

        for (int row = -size - 1; row <= size + 1; row++) {
            // the rim of a row reaches as far as the rows next to it do, and a pixel further
            int from = Integer.MAX_VALUE, to = Integer.MIN_VALUE;
            for (int near = row - 1; near <= row + 1; near++) {
                if (Math.abs(near) > size) continue;
                from = Math.min(from, start(near) - 1);
                to = Math.max(to, end(size, near) + 1);
            }

            if (Math.abs(row) > size) {
                // above and below the arrow there is only rim
                piece(graphics, middleX, middleY + row, size, pointing, from, to, solid | RIM);
            } else {
                piece(graphics, middleX, middleY + row, size, pointing, from, start(row), solid | RIM);
                piece(graphics, middleX, middleY + row, size, pointing, start(row), end(size, row), solid | WHITE);
                piece(graphics, middleX, middleY + row, size, pointing, end(size, row), to, solid | RIM);
            }
        }
    }

    // a piece of one row of an arrow: `from` and `to` are counted from the arrow's tip, which
    // is on the left of an arrow that points left
    private static void piece(GuiGraphics graphics, int middleX, int y, int size, int pointing, int from, int to, int colour) {
        int left = pointing < 0 ? middleX - size - 1 + from : middleX + size + 2 - to;
        graphics.fill(left, y, left + (to - from), y + 1, colour);
    }

    // where a row of the arrow starts and ends, counted from its tip: `row` 0 is the middle one
    private static int start(int row) {
        return Math.abs(row);
    }

    private static int end(int size, int row) {
        // the three middle rows are the shaft, as long again as the head is
        return Math.abs(row) <= 1 ? 2 * size + 3 : size + 1;
    }
}
