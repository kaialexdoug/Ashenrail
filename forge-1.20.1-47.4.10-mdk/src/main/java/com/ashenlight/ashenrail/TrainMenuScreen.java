package com.ashenlight.ashenrail;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// The train menu, opened with its key (G) by someone riding a train. It has the switches (see
// MenuSwitch): the power switch, if they are in a locomotive; the light switch of the car they are
// riding, if that car has lights inside; and one for the lights of every car of the train at once.
// Under them are the two buttons that let go of the cars in front and at the back (see
// DecoupleButton), and one to close the menu. It looks like the game's own menus, and the game
// goes on behind it.
//
// (The steam locomotive's menu is another one, because there is fuel to put into it: see
// SteamLocomotiveScreen.)
public class TrainMenuScreen extends Screen {
    private static final Component THIS_CAR = Component.translatable("gui.ashenrail.train_menu.lights.this_car");
    private static final Component ALL_CARS = Component.translatable("gui.ashenrail.train_menu.lights.all_cars");

    private static final int ROW_STEP = 24;

    // the car the menu was opened in
    private final TrainCar car;
    private final List<MenuSwitch> switches = new ArrayList<>();
    private final DecoupleButton front, back;
    private int top;

    public TrainMenuScreen(TrainCar car) {
        super(Component.translatable("gui.ashenrail.train_menu"));
        this.car = car;
        this.front = new DecoupleButton(car, true);
        this.back = new DecoupleButton(car, false);
    }

    @Override
    protected void init() {
        this.switches.clear();
        if (this.car.hasPowerSwitch()) this.switches.add(new MenuSwitch.Power(this.car));
        if (this.car.hasInteriorLights()) this.switches.add(new MenuSwitch.Lights(this.car, THIS_CAR, false));
        this.switches.add(new MenuSwitch.Lights(this.car, ALL_CARS, true));

        // the title, the switches and the other buttons, about the middle of the screen
        this.top = this.height / 2 - 28 - (this.switches.size() + 1) * ROW_STEP / 2;
        int y = this.top + 20;
        for (MenuSwitch menuSwitch : this.switches) {
            this.addRenderableWidget(menuSwitch.makeButton(this.width / 2 - 100, y, 200, 20));
            y += ROW_STEP;
        }
        this.addRenderableWidget(this.front.makeButton(this.width / 2 - 100, y, 98, 20));
        this.addRenderableWidget(this.back.makeButton(this.width / 2 + 2, y, 98, 20));
        y += ROW_STEP;

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.width / 2 - 100, y + 8, 200, 20)
                .build());
    }

    // the menu belongs to the car: it shuts when its rider gets off, or the car is gone
    @Override
    public void tick() {
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.player.getVehicle() != this.car) {
            this.onClose();
            return;
        }
        for (MenuSwitch menuSwitch : this.switches) menuSwitch.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.top, 0xFFFFFF);
        for (MenuSwitch menuSwitch : this.switches) menuSwitch.refresh();
        this.front.refresh();
        this.back.refresh();
        super.render(graphics, mouseX, mouseY, partialTicks);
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
