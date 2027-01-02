package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.DieselLocomotive;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

// The train menu, opened with its key (G) by someone riding a train: a panel like the steam
// locomotive's, which has one of its own (see SteamLocomotiveScreen). On the left are the switches
// (see MenuSwitch): the power switch, if it is a locomotive's; the lights of this car, if it has some;
// and the lights of every car of the train at once. Under them are the two buttons that let go of the
// cars in front and at the back (see DecoupleButton), and in a locomotive, across the panel, the slider
// for the speed limit (see SpeedLimitSlider). The train's name is at the top, if it has one. On the
// right is the diesel locomotive's tank, with as much oil in it as there is, and in a car that is not a
// locomotive a picture of the car. The electric locomotive has nothing there, and its buttons reach
// across the whole panel. The player's things are below. Beside a locomotive's menu there is a panel for
// the train's schedule (see SchedulePanel).
//
// The picture of the panel is made by model_tools/SteamMenuTexture.java.
public class TrainMenuScreen extends AbstractContainerScreen<TrainMenu> {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/train_menu.png");
    private static final ResourceLocation OIL = new ResourceLocation(AshenRail.MODID, "block/oil_still");
    private static final int OIL_COLOUR = 0xFFFFFF, OIL_SURFACE = 0x40FFFFFF;

    private static final Component CAB_LIGHTS = Component.translatable("gui.ashenrail.train_menu.lights.cab");
    private static final Component CAR_LIGHTS = Component.translatable("gui.ashenrail.train_menu.lights.car");
    private static final Component ALL_LIGHTS = Component.translatable("gui.ashenrail.train_menu.lights.all");

    // the buttons, one under the other. (The panel is made for five of them; fewer stand in the middle.)
    private static final int BUTTON_X = 8, BUTTON_Y = 19, BUTTON_WIDTH = 96, FULL_WIDTH = 160, BUTTON_HEIGHT = 16, BUTTON_STEP = 18;
    private static final int MOST_BUTTONS = 5;

    // the tank, or the box with the picture of the car in its place: where it is on the panel, and
    // where the backs of the two are on the picture, outside of the panel
    private static final int TANK_X = 112, TANK_Y = 28;
    private static final int BACK_U = 176, TANK_V = 72, BOX_V = 144;
    private static final float CAR_SIZE = 62.0f, CAR_YAW = 35.0f, CAR_PITCH = 20.0f;

    // The slider, in a row of its own under the buttons, that the panel is taller by: its picture is cut
    // there, and a plain piece of it is put in between.
    private static final int LIMIT_Y = BUTTON_Y + MOST_BUTTONS * BUTTON_STEP;
    private static final int CUT = 110, PLAIN = 40;

    private final List<MenuSwitch> switches = new ArrayList<>();
    private DecoupleButton front, back;
    private SpeedLimitSlider limit;
    private SchedulePanel schedule;

    public TrainMenuScreen(TrainMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 206 + (menu.getCar() != null && menu.getCar().isLocomotive() ? TrainMenu.LIMIT_ROW : 0);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        TrainCar car = this.menu.getCar();
        if (car == null) return;

        this.switches.clear();
        if (car.hasPowerSwitch()) this.switches.add(new MenuSwitch.Power(car));
        if (car.hasInteriorLights()) this.switches.add(new MenuSwitch.Lights(car, car.hasPowerSwitch() ? CAB_LIGHTS : CAR_LIGHTS, false));
        this.switches.add(new MenuSwitch.Lights(car, ALL_LIGHTS, true));
        this.front = new DecoupleButton(car, true);
        this.back = new DecoupleButton(car, false);

        int width = hasTank(car) || hasPicture(car) ? BUTTON_WIDTH : FULL_WIDTH;
        if (car.isLocomotive()) this.leftPos = Math.max(0, Math.min(this.leftPos, this.width - this.imageWidth - SchedulePanel.ROOM));
        int x = this.leftPos + BUTTON_X, y = this.topPos + BUTTON_Y + (MOST_BUTTONS - this.switches.size() - 2) * BUTTON_STEP / 2;
        for (MenuSwitch menuSwitch : this.switches) {
            this.addRenderableWidget(menuSwitch.makeButton(x, y, width, BUTTON_HEIGHT));
            y += BUTTON_STEP;
        }
        this.addRenderableWidget(this.front.makeButton(x, y, width, BUTTON_HEIGHT));
        this.addRenderableWidget(this.back.makeButton(x, y + BUTTON_STEP, width, BUTTON_HEIGHT));
        if (car.isLocomotive()) {
            this.limit = this.addRenderableWidget(new SpeedLimitSlider(car, x, this.topPos + LIMIT_Y, FULL_WIDTH, BUTTON_HEIGHT));
            this.schedule = new SchedulePanel(car, this.menu.schedule, this.leftPos + this.imageWidth, this.topPos, this::addRenderableWidget);
        }
    }

    // what is at the right of the buttons
    private static boolean hasTank(TrainCar car) {
        return car instanceof DieselLocomotive;
    }

    private static boolean hasPicture(TrainCar car) {
        return car != null && !car.isLocomotive();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (MenuSwitch menuSwitch : this.switches) menuSwitch.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        for (MenuSwitch menuSwitch : this.switches) menuSwitch.refresh();
        if (this.front != null) {
            this.front.refresh();
            this.back.refresh();
        }
        if (this.limit != null) {
            this.limit.refresh();
            this.schedule.refresh();
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        int taller = this.limit == null ? 0 : TrainMenu.LIMIT_ROW;
        graphics.blit(PANEL, this.leftPos, this.topPos, 0, 0, this.imageWidth, CUT);
        graphics.blit(PANEL, this.leftPos, this.topPos + CUT, 0, PLAIN, this.imageWidth, taller);
        graphics.blit(PANEL, this.leftPos, this.topPos + CUT + taller, 0, CUT, this.imageWidth, this.imageHeight - taller - CUT);
        if (this.schedule != null) this.schedule.draw(graphics);

        TrainCar car = this.menu.getCar();
        int x = this.leftPos + TANK_X, y = this.topPos + TANK_Y, width = TankGauge.WIDTH, height = TankGauge.HEIGHT;
        if (car instanceof DieselLocomotive diesel) {
            graphics.blit(PANEL, x, y, BACK_U, TANK_V, width, height);
            TankGauge.draw(graphics, PANEL, x, y, diesel.getOil(), DieselLocomotive.MAX_OIL, OIL, OIL_COLOUR, OIL_SURFACE);
        } else if (hasPicture(car)) {
            graphics.blit(PANEL, x, y, BACK_U, BOX_V, width, height);
            String id = car.getTextureId();
            graphics.enableScissor(x + 1, y + 1, x + width - 1, y + height - 1);
            TrainCarItemRenderer.drawInMenu(graphics, id, x + width / 2, y + height / 2, CAR_SIZE, CAR_YAW, CAR_PITCH);
            graphics.disableScissor();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        FittedText.draw(graphics, this.font, this.title, this.titleLabelX, this.titleLabelY, this.imageWidth - 2 * this.titleLabelX, false, 0x404040);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x404040, false);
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

    // (a click on the panel beside it does not throw away what is on the pointer)
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button) && (this.schedule == null || !this.schedule.isOver(mouseX, mouseY));
    }

    private boolean isOverTank(double mouseX, double mouseY) {
        return this.menu.getCar() instanceof DieselLocomotive && this.isHovering(TANK_X, TANK_Y, TankGauge.WIDTH, TankGauge.HEIGHT, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return this.isOverTank(mouseX, mouseY) && TankGauge.click(this.menu, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (this.isOverTank(mouseX, mouseY) && this.menu.getCar() instanceof DieselLocomotive diesel) {
            graphics.renderComponentTooltip(this.font, TankGauge.amount("gui.ashenrail.train_menu.oil", diesel.getOil(),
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
}
