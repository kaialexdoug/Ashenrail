package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.DieselLocomotive;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

// The diesel locomotive's train menu: a panel like the steam locomotive's (see SteamLocomotiveScreen),
// with only the buttons, on the left, and the tank, on the right, with as much oil in it as there is.
// The picture of the panel is made by model_tools/SteamMenuTexture.java.
public class DieselLocomotiveScreen extends Screen {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/diesel_locomotive.png");
    private static final ResourceLocation OIL = new ResourceLocation(AshenRail.MODID, "block/oil_still");
    private static final int OIL_COLOUR = 0xFFFFFF, OIL_SURFACE = 0x40FFFFFF;

    private static final Component CAB_LIGHTS = Component.translatable("gui.ashenrail.train_menu.lights.cab");
    private static final Component ALL_LIGHTS = Component.translatable("gui.ashenrail.train_menu.lights.all");

    // where things are on the panel
    private static final int WIDTH = 176, HEIGHT = 116;
    private static final int TITLE_X = 8, TITLE_Y = 6, WRITING = 0x404040;
    private static final int BUTTON_X = 8, BUTTON_Y = 19, BUTTON_WIDTH = 96, BUTTON_HEIGHT = 16, BUTTON_STEP = 18;
    private static final int TANK_X = 112, TANK_Y = 28;

    private final DieselLocomotive locomotive;
    private final List<MenuSwitch> switches;
    private final DecoupleButton front, back;
    private int left, top;

    public DieselLocomotiveScreen(DieselLocomotive locomotive) {
        super(Component.translatable("gui.ashenrail.diesel_locomotive"));
        this.locomotive = locomotive;
        this.switches = List.of(new MenuSwitch.Power(locomotive), new MenuSwitch.Lights(locomotive, CAB_LIGHTS, false),
                new MenuSwitch.Lights(locomotive, ALL_LIGHTS, true));
        this.front = new DecoupleButton(locomotive, true);
        this.back = new DecoupleButton(locomotive, false);
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;

        int x = this.left + BUTTON_X, y = this.top + BUTTON_Y;
        for (MenuSwitch menuSwitch : this.switches) {
            this.addRenderableWidget(menuSwitch.makeButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT));
            y += BUTTON_STEP;
        }
        this.addRenderableWidget(this.front.makeButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT));
        this.addRenderableWidget(this.back.makeButton(x, y + BUTTON_STEP, BUTTON_WIDTH, BUTTON_HEIGHT));
    }

    // it shuts when its rider gets off, or the locomotive is gone
    @Override
    public void tick() {
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.player.getVehicle() != this.locomotive) {
            this.onClose();
            return;
        }
        for (MenuSwitch menuSwitch : this.switches) menuSwitch.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.blit(PANEL, this.left, this.top, 0, 0, WIDTH, HEIGHT);
        graphics.drawString(this.font, this.title, this.left + TITLE_X, this.top + TITLE_Y, WRITING, false);

        int x = this.left + TANK_X, y = this.top + TANK_Y;
        TankGauge.draw(graphics, PANEL, x, y, this.locomotive.getOil(), DieselLocomotive.MAX_OIL, OIL, OIL_COLOUR, OIL_SURFACE);

        for (MenuSwitch menuSwitch : this.switches) menuSwitch.refresh();
        this.front.refresh();
        this.back.refresh();
        super.render(graphics, mouseX, mouseY, partialTicks);

        if (mouseX >= x && mouseX < x + TankGauge.WIDTH && mouseY >= y && mouseY < y + TankGauge.HEIGHT) {
            graphics.renderComponentTooltip(this.font, TankGauge.amount("gui.ashenrail.train_menu.oil", this.locomotive.getOil(),
                    DieselLocomotive.MAX_OIL, DieselLocomotive.UNITS_IN_BUCKET), mouseX, mouseY);
        }
    }

    // the key that opened the menu closes it again
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientModEvents.MENU_KEY.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // the train does not stop while its menu is open
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
