package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

// The steam locomotive's train menu: a panel like a furnace's. At the top left are the two buttons for
// decoupling (see DecoupleButton), and the switch for the lights of the train's other cars, if any of them
// has some. At the top right is the boiler, with as much water in it as there is (see TankGauge). Under it is
// the fire, and to the left of that the place for the fuel. The flame is gray while the fire is out; lit, it
// burns down as a furnace's does, over the time that one piece of fuel lasts. Under these are the light that
// says whether the locomotive is using fuel, the same as on the driver's display (see LeverHud: it has no
// power switch), and how much coal the tender has. Beside it there is a panel for the train's schedule (see
// SchedulePanel).
//
// The picture of the panel is made by model_tools/SteamMenuTexture.java. The water is the game's
// own water.
public class SteamLocomotiveScreen extends AbstractContainerScreen<SteamLocomotiveMenu> {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/steam_locomotive.png");
    private static final ResourceLocation WATER = new ResourceLocation("block/water_still");
    // the colour that the game gives its gray picture of water in most places
    private static final int WATER_COLOUR = 0x3F76E4, WATER_SURFACE = 0x60FFFFFF;

    // where things are on the panel, and on the picture outside of it
    private static final int TANK_X = 112, TANK_Y = 7;
    private static final int FLAME_X = 120, FLAME_Y = 82, FLAME_SIZE = 40;
    private static final int FLAME_U = 176, FLAME_V = 80;
    private static final int HINT_U = 176, HINT_V = 128;

    private static final Component USING_FUEL = Component.translatable("hud.ashenrail.using_fuel");
    private static final Component NO_POWER = Component.translatable("hud.ashenrail.no_power");
    private static final Component CHUTE_CLOSED = Component.translatable("gui.ashenrail.train_menu.chute_closed");

    private static final int WRITING = 0x404040;   // as on the game's own panels
    private static final int WARNING = 0xB02020;

    // the light for using fuel, with its rim, in the colours of the one on the driver's display
    private static final int LIGHT_X = 9, LIGHT_Y = 118, LIGHT = 7;
    private static final int LIGHT_RIM = 0xFF000000, LIGHT_DARK = 0xFF1F4D22, LIGHT_LIT = 0xFF4FC456;

    // the buttons, one under the other
    private static final int BUTTON_X = 8, BUTTON_Y = 24, BUTTON_WIDTH = 96, BUTTON_HEIGHT = 16, BUTTON_STEP = 18;

    // the slider for the speed limit, across the panel
    private static final int LIMIT_Y = 128, LIMIT_WIDTH = 160;
    // the title has the room beside the tank
    private static final int TITLE_WIDTH = 100;

    private DecoupleButton front, back;
    private SpeedLimitSlider limit;
    private MenuSwitch lights;
    private SchedulePanel schedule;

    public SteamLocomotiveScreen(SteamLocomotiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 240;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        SteamLocomotive locomotive = this.menu.getLocomotive();
        if (locomotive == null) return;

        this.leftPos = Math.max(0, Math.min(this.leftPos, this.width - this.imageWidth - SchedulePanel.ROOM));
        int x = this.leftPos + BUTTON_X, y = this.topPos + BUTTON_Y;
        this.front = new DecoupleButton(locomotive, true);
        this.back = new DecoupleButton(locomotive, false);
        this.addRenderableWidget(this.front.makeButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT));
        this.addRenderableWidget(this.back.makeButton(x, y + BUTTON_STEP, BUTTON_WIDTH, BUTTON_HEIGHT));

        // (there are no lights in this locomotive: this switch is for the other cars)
        this.lights = new MenuSwitch.Lights(locomotive, Component.translatable("gui.ashenrail.train_menu.lights.all"), true);
        this.addRenderableWidget(this.lights.makeButton(x, y + 2 * BUTTON_STEP, BUTTON_WIDTH, BUTTON_HEIGHT));
        this.showLights();

        this.limit = this.addRenderableWidget(new SpeedLimitSlider(locomotive, x, this.topPos + LIMIT_Y, LIMIT_WIDTH, BUTTON_HEIGHT));
        this.schedule = new SchedulePanel(locomotive, this.menu.schedule, this.leftPos + this.imageWidth, this.topPos, this::addRenderableWidget);
    }

    private void showLights() {
        this.lights.button.visible = this.menu.getLocomotive().getTrainLights() != TrainCar.TRAIN_LIGHTS_NONE;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.lights != null) this.lights.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        if (this.lights != null) {
            this.front.refresh();
            this.back.refresh();
            this.lights.refresh();
            this.showLights();
            this.limit.refresh();
            this.schedule.refresh();
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        int left = this.leftPos, top = this.topPos;
        graphics.blit(PANEL, left, top, 0, 0, this.imageWidth, this.imageHeight);
        if (this.schedule != null) this.schedule.draw(graphics);

        SteamLocomotive locomotive = this.menu.getLocomotive();
        TankGauge.draw(graphics, PANEL, left + TANK_X, top + TANK_Y, locomotive == null ? 0 : locomotive.getWater(), SteamLocomotive.MAX_WATER,
                WATER, WATER_COLOUR, WATER_SURFACE);

        // the light for using fuel. (With no fuel or no water there is red writing instead.)
        if (locomotive != null && locomotive.isSupplied()) {
            int x = left + LIGHT_X, y = top + LIGHT_Y;
            graphics.fill(x, y, x + LIGHT, y + LIGHT, LIGHT_RIM);
            graphics.fill(x + 1, y + 1, x + LIGHT - 1, y + LIGHT - 1, locomotive.isUsingFuel() ? LIGHT_LIT : LIGHT_DARK);
        }

        // the flame, as much of it as there is time left in what is burning
        if (locomotive != null && locomotive.isFireLit()) {
            int tall = Mth.clamp(Mth.ceil(locomotive.getFireLeft() * FLAME_SIZE / (float) Math.max(1, locomotive.getFireTotal())), 1, FLAME_SIZE);
            int down = FLAME_SIZE - tall;
            graphics.blit(PANEL, left + FLAME_X, top + FLAME_Y + down, FLAME_U, FLAME_V + down, FLAME_SIZE, tall);
        }

        // a faint piece of coal where the fuel goes, while there is none
        if (!this.menu.hasFuelInPlace()) {
            graphics.blit(PANEL, left + SteamLocomotiveMenu.FUEL_X, top + SteamLocomotiveMenu.FUEL_Y, HINT_U, HINT_V, 16, 16);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        FittedText.draw(graphics, this.font, this.title, this.titleLabelX, this.titleLabelY, TITLE_WIDTH, false, WRITING);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, WRITING, false);

        SteamLocomotive locomotive = this.menu.getLocomotive();
        if (locomotive == null) return;

        if (locomotive.isSupplied()) graphics.drawString(this.font, USING_FUEL, LIGHT_X + LIGHT + 3, LIGHT_Y, WRITING, false);
        else graphics.drawString(this.font, NO_POWER, LIGHT_X, LIGHT_Y, WARNING, false);

        // how much there is in the tender behind, if there is one, and whether it is shut in
        Tender tender = locomotive.getTenderBehind();
        if (tender != null) {
            if (!tender.isChuteOpen()) graphics.drawString(this.font, CHUTE_CLOSED, 45, 109, WARNING, false);
            Component coal = Component.translatable("gui.ashenrail.train_menu.tender", tender.getCoal(), Tender.MAX_COAL);
            graphics.drawString(this.font, coal, this.imageWidth - 8 - this.font.width(coal), LIGHT_Y, WRITING, false);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        SteamLocomotive locomotive = this.menu.getLocomotive();
        // (with something on the pointer, only the tank still says how much is in it)
        boolean overTank = this.isHovering(TANK_X, TANK_Y, TankGauge.WIDTH, TankGauge.HEIGHT, mouseX, mouseY);
        if (locomotive == null || !this.menu.getCarried().isEmpty() && !overTank) return;

        if (this.isHovering(LIGHT_X, LIGHT_Y, 65, LIGHT, mouseX, mouseY)) {
            Component says = locomotive.isSupplied() ? Component.translatable("gui.ashenrail.train_menu.using_fuel.tooltip") : locomotive.getNoPowerMessage();
            graphics.renderTooltip(this.font, this.font.split(says, 170), mouseX, mouseY);
        } else if (overTank) {
            graphics.renderComponentTooltip(this.font, TankGauge.amount("gui.ashenrail.train_menu.water", locomotive.getWater(),
                    SteamLocomotive.MAX_WATER, SteamLocomotive.UNITS_IN_BUCKET), mouseX, mouseY);
        } else if (this.isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            if (locomotive.isFireLit()) {
                lines.add(Component.translatable("gui.ashenrail.train_menu.fire", locomotive.getFireLeft()));
                if (!locomotive.isUsingFuel()) {
                    lines.add(Component.translatable("gui.ashenrail.train_menu.fire.resting").withStyle(ChatFormatting.GRAY));
                }
            } else {
                lines.add(Component.translatable("gui.ashenrail.train_menu.fire.out"));
            }
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double movedX, double movedY) {
        return this.limit != null && this.limit.pull(mouseX, mouseY, button, movedX, movedY)
                || super.mouseDragged(mouseX, mouseY, button, movedX, movedY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.limit != null) this.limit.letGo();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return this.isHovering(TANK_X, TANK_Y, TankGauge.WIDTH, TankGauge.HEIGHT, mouseX, mouseY) && TankGauge.click(this.menu, button)
                || super.mouseClicked(mouseX, mouseY, button);
    }

    // (a click on the panel beside it does not throw away what is on the pointer)
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button) && (this.schedule == null || !this.schedule.isOver(mouseX, mouseY));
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
}
