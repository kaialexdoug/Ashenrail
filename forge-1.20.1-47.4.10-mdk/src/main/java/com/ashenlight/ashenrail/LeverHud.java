package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.Locale;

// The driving lever on the left of the screen, shown to whoever is driving a locomotive.
//
// It is a column of steps: the power steps at the top in green, neutral in the middle, the
// brake steps at the bottom in red. The steps between neutral and where the lever stands are
// lit, a handle marks the step itself, and its name (P1 to P5, N, B1 to B5) is written beside
// it. Underneath is how fast the locomotive is going, with the unit chosen in the settings on
// a line of its own so that the panel stays as narrow as the lever. Below the panel, outside
// it, are two lights: one that is bright green while the reverser is set to go backward, and
// under it one that is bright green while the locomotive is switched on (the steam locomotive has no
// switch: its light says whether it is using fuel) - or, where that one would be, "No Power" in red
// while the locomotive has nothing to run on where it stands.
// Drawn with plain rectangles in the colours of Minecraft's own panels, so it needs no texture.
public final class LeverHud {

    private LeverHud() {}

    public static final IGuiOverlay OVERLAY = LeverHud::render;

    // sizes, in GUI pixels
    private static final int LEFT = 4;          // from the edge of the screen to the panel
    private static final int PAD = 5;           // from the edge of the panel to what is in it
    private static final int STEP_WIDTH = 10;
    private static final int STEP_HEIGHT = 6;
    private static final int STEP_GAP = 1;
    private static final int NAME_WIDTH = 12;   // room for "P5" beside the column
    private static final int LINE = 9;          // one line of writing
    private static final int LIGHT = 7;         // the reverser's light, with its rim
    private static final int BELOW = 3;         // from the panel to the reverser's light under it
    private static final int BETWEEN = 3;       // from that light to the power switch's under it

    // Minecraft's panel colours
    private static final int PANEL = 0xFFC6C6C6;
    private static final int PANEL_LIGHT = 0xFFFFFFFF;
    private static final int PANEL_SHADE = 0xFF555555;
    private static final int OUTLINE = 0xFF000000;
    private static final int SLOT_SHADE = 0xFF373737;
    private static final int SLOT = 0xFF2B2B2B;
    private static final int WRITING = 0x404040;
    private static final int WRITING_OUTSIDE = 0xFFFFFF;   // on the bare screen, with a shadow
    private static final int WRITING_WARNING = 0xFF5555;   // the same, in the game's red

    // a step that is not lit, and one that is
    private static final int POWER_DARK = 0xFF1F4D22;
    private static final int POWER_LIT = 0xFF4FC456;
    private static final int BRAKE_DARK = 0xFF5A1D1D;
    private static final int BRAKE_LIT = 0xFFDB3E3E;
    private static final int NEUTRAL = 0xFF6E6E6E;

    private static final int HANDLE = 0xFFE4E4E4;
    private static final int HANDLE_SHADE = 0xFF7D7D7D;

    private static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int screenWidth, int screenHeight) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null) return;
        if (!(mc.player.getVehicle() instanceof TrainCar car) || !car.isDriver(mc.player)) return;

        Font font = mc.font;
        int lever = car.getLever();
        int steps = TrainCar.LEVER_STEPS * 2 + 1;

        ClientConfig.SpeedUnit unit = ClientConfig.SPEED_UNIT.get();
        String speed = String.format(Locale.ROOT, "%.1f", car.getAbsSpeed() * 20.0d * unit.perMeterPerSecond);
        String reversed = I18n.get("hud.ashenrail.reversed");

        // the panel is as wide as the lever with the step's name beside it. (The speed and
        // its unit are narrower than that; they are measured anyway, the speed at its longest,
        // so that nothing can stick out or make the panel change size.)
        int columnHeight = steps * STEP_HEIGHT + (steps - 1) * STEP_GAP;
        int leverWidth = (STEP_WIDTH + 2) + 4 + NAME_WIDTH;
        int inside = Math.max(leverWidth, Math.max(font.width("88.8"), font.width(unit.label)));
        int width = PAD + inside + PAD;
        int height = PAD + (columnHeight + 2) + 4 + LINE + LINE + PAD - 1;
        int left = LEFT;
        int top = (screenHeight - height) / 2;

        // the panel: a black outline, a light edge at the top and left, a dark one at the bottom and right
        graphics.fill(left, top, left + width, top + height, OUTLINE);
        graphics.fill(left + 1, top + 1, left + width - 1, top + height - 1, PANEL_SHADE);
        graphics.fill(left + 1, top + 1, left + width - 2, top + height - 2, PANEL_LIGHT);
        graphics.fill(left + 2, top + 2, left + width - 2, top + height - 2, PANEL);

        // the column the steps sit in, sunk into the panel like an inventory slot
        int columnLeft = left + PAD + (inside - leverWidth) / 2, columnTop = top + PAD;
        graphics.fill(columnLeft, columnTop, columnLeft + STEP_WIDTH + 2, columnTop + columnHeight + 2, PANEL_LIGHT);
        graphics.fill(columnLeft, columnTop, columnLeft + STEP_WIDTH + 1, columnTop + columnHeight + 1, SLOT_SHADE);
        graphics.fill(columnLeft + 1, columnTop + 1, columnLeft + STEP_WIDTH + 1, columnTop + columnHeight + 1, SLOT);

        int handleY = 0;
        for (int row = 0; row < steps; row++) {
            // the top row is the highest power step, the bottom row the hardest brake step
            int step = TrainCar.LEVER_STEPS - row;
            int x = columnLeft + 1, y = columnTop + 1 + row * (STEP_HEIGHT + STEP_GAP);

            boolean lit = (step > 0 && step <= lever) || (step < 0 && step >= lever);
            int colour = step > 0 ? (lit ? POWER_LIT : POWER_DARK) : step < 0 ? (lit ? BRAKE_LIT : BRAKE_DARK) : NEUTRAL;
            graphics.fill(x, y, x + STEP_WIDTH, y + STEP_HEIGHT, colour);

            if (step == lever) handleY = y;
        }

        // the handle, a little wider than the column
        int handleLeft = columnLeft - 2, handleRight = columnLeft + STEP_WIDTH + 4;
        graphics.fill(handleLeft, handleY - 1, handleRight, handleY + STEP_HEIGHT + 1, OUTLINE);
        graphics.fill(handleLeft + 1, handleY, handleRight - 1, handleY + STEP_HEIGHT, HANDLE_SHADE);
        graphics.fill(handleLeft + 1, handleY, handleRight - 2, handleY + STEP_HEIGHT - 1, PANEL_LIGHT);
        graphics.fill(handleLeft + 2, handleY + 1, handleRight - 2, handleY + STEP_HEIGHT - 1, HANDLE);

        // the name of the step, beside the handle
        String name = lever > 0 ? "P" + lever : lever < 0 ? "B" + -lever : "N";
        graphics.drawString(font, name, handleRight + 2, handleY - 1, WRITING, false);

        // how fast it is going, and under that what it is measured in
        int middle = left + width / 2;
        int speedTop = columnTop + columnHeight + 2 + 4;
        graphics.drawString(font, speed, middle - (font.width(speed) - 1) / 2, speedTop, WRITING, false);
        graphics.drawString(font, unit.label, middle - (font.width(unit.label) - 1) / 2, speedTop + LINE, WRITING, false);

        // the reverser's light, under the panel: bright green while the locomotive is set to
        // go backward, dark green while it is not. It is on the bare screen, so it has a black
        // rim, and its label is written the way the game writes on the screen itself.
        int lightLeft = left, lightTop = top + height + BELOW;
        graphics.fill(lightLeft, lightTop, lightLeft + LIGHT, lightTop + LIGHT, OUTLINE);
        graphics.fill(lightLeft + 1, lightTop + 1, lightLeft + LIGHT - 1, lightTop + LIGHT - 1, car.isReversed() ? POWER_LIT : POWER_DARK);
        graphics.drawString(font, reversed, lightLeft + LIGHT + 3, lightTop, WRITING_OUTSIDE, true);

        // Under it, the same kind of light for the power switch: bright while the locomotive
        // is switched on, or, on the steam locomotive, which has no switch, while it is using
        // fuel. A locomotive that has nothing to run on where it stands - an electric one that
        // is not on live powered track, a steam one with no fuel or water - cannot run at all:
        // it has no light there, and says so in red instead.
        int powerTop = lightTop + LIGHT + BETWEEN;
        if (!car.isSupplied()) {
            graphics.drawString(font, I18n.get("hud.ashenrail.no_power"), lightLeft, powerTop, WRITING_WARNING, true);
            return;
        }
        boolean lit = car instanceof SteamLocomotive steam ? steam.isUsingFuel() : car.isPowered();
        String label = I18n.get(car.hasPowerSwitch() ? "hud.ashenrail.powered" : "hud.ashenrail.using_fuel");
        graphics.fill(lightLeft, powerTop, lightLeft + LIGHT, powerTop + LIGHT, OUTLINE);
        graphics.fill(lightLeft + 1, powerTop + 1, lightLeft + LIGHT - 1, powerTop + LIGHT - 1, lit ? POWER_LIT : POWER_DARK);
        graphics.drawString(font, label, lightLeft + LIGHT + 3, powerTop, WRITING_OUTSIDE, true);
    }
}
