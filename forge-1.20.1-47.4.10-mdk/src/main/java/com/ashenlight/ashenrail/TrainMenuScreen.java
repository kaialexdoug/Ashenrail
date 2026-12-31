package com.ashenlight.ashenrail;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

// The train menu, opened with its key (G) by someone riding a train. It has the light switches:
// one for the car they are riding, if that car has lights inside, and one for every car of the
// train at once. Each is a button that says how the switch is set - "Lights (this car): Auto" -
// and sets it to the next setting when it is pressed. And there is a button to close the menu.
// It looks like the game's own menus, and the game goes on behind it.
public class TrainMenuScreen extends Screen {
    private static final Component THIS_CAR = Component.translatable("gui.ashenrail.train_menu.lights.this_car");
    private static final Component ALL_CARS = Component.translatable("gui.ashenrail.train_menu.lights.all_cars");
    private static final Component MIXED = Component.translatable("gui.ashenrail.train_menu.lights.mixed");
    private static final Component NONE = Component.translatable("gui.ashenrail.train_menu.lights.none");
    private static final Component AUTO_TIP = Component.translatable("gui.ashenrail.train_menu.lights.auto.tooltip");

    // The settings a switch goes round when its button is pressed (and, with shift held, the
    // other way round).
    private static final LightMode[] ROUND = {LightMode.OFF, LightMode.ON, LightMode.AUTO};
    // For how many ticks at most a button shows what was asked for before the server has said
    // so: it answers at once to the press, and still ends up at what the switch really is.
    private static final int ASKED_FOR = 20;

    private static final int ROW_STEP = 24;

    // the car the menu was opened in
    private final TrainCar car;
    private final List<LightSwitch> switches = new ArrayList<>();
    private int top;

    public TrainMenuScreen(TrainCar car) {
        super(Component.translatable("gui.ashenrail.train_menu"));
        this.car = car;
    }

    @Override
    protected void init() {
        this.switches.clear();
        if (this.car.hasInteriorLights()) this.switches.add(new LightSwitch(THIS_CAR, false));
        this.switches.add(new LightSwitch(ALL_CARS, true));

        // the title, the switches and the button to close, about the middle of the screen
        this.top = this.height / 2 - 28 - this.switches.size() * ROW_STEP / 2;
        int y = this.top + 20;
        for (LightSwitch lightSwitch : this.switches) {
            this.addRenderableWidget(lightSwitch.makeButton(this.width / 2 - 100, y));
            y += ROW_STEP;
        }

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.width / 2 - 100, y + 8, 200, 20)
                .build());
    }

    // the setting after this one (a train whose cars are at different settings: all on first)
    private static LightMode next(int setting, boolean backwards) {
        for (int i = 0; i < ROUND.length; i++) {
            if (ROUND[i].id() == setting) return ROUND[(i + (backwards ? ROUND.length - 1 : 1)) % ROUND.length];
        }
        return backwards ? LightMode.OFF : LightMode.ON;
    }

    private static Component settingName(int setting) {
        if (setting == TrainCar.TRAIN_LIGHTS_MIXED) return MIXED;
        if (setting == TrainCar.TRAIN_LIGHTS_NONE) return NONE;
        return Component.translatable(LightMode.byId(setting).translationKey());
    }

    // One light switch of the menu: this car's, or the one for every car of the train.
    private final class LightSwitch {
        private final Component name;
        private final boolean wholeTrain;
        private Button button;
        // what the button was last pressed to, until the server says the same (or does not)
        private LightMode asked = null;
        private int askedTicks = 0;
        // the setting the button says now
        private int shown = Integer.MIN_VALUE;

        LightSwitch(Component name, boolean wholeTrain) {
            this.name = name;
            this.wholeTrain = wholeTrain;
        }

        Button makeButton(int x, int y) {
            this.button = Button.builder(this.name, pressed -> this.press()).bounds(x, y, 200, 20).build();
            this.shown = Integer.MIN_VALUE;
            this.refresh();
            return this.button;
        }

        // The server sets a switch and tells every client, this one too: how the switch is
        // really set. (For all cars: the setting they share, or that they differ, or that the
        // train has no lights at all.)
        private int told() {
            return this.wholeTrain ? TrainMenuScreen.this.car.getTrainLights() : TrainMenuScreen.this.car.getInteriorLightMode().id();
        }

        private int setting() {
            return this.asked != null ? this.asked.id() : this.told();
        }

        private void press() {
            this.asked = next(this.setting(), Screen.hasShiftDown());
            this.askedTicks = ASKED_FOR;
            NetworkPacket.CHANNEL.sendToServer(new LightRequest(this.asked, this.wholeTrain));
            this.refresh();
        }

        void tick() {
            if (this.asked != null && (--this.askedTicks <= 0 || this.told() == this.asked.id())) this.asked = null;
        }

        void refresh() {
            int setting = this.setting();
            if (setting == this.shown) return;
            this.shown = setting;
            this.button.setMessage(CommonComponents.optionNameValue(this.name, settingName(setting)));
            this.button.setTooltip(setting == LightMode.AUTO.id() ? Tooltip.create(AUTO_TIP) : null);
            // a train with no lights in any car has no switch to set
            this.button.active = setting != TrainCar.TRAIN_LIGHTS_NONE;
        }
    }

    // the menu belongs to the car: it shuts when its rider gets off, or the car is gone
    @Override
    public void tick() {
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.player.getVehicle() != this.car) {
            this.onClose();
            return;
        }
        for (LightSwitch lightSwitch : this.switches) lightSwitch.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.top, 0xFFFFFF);
        for (LightSwitch lightSwitch : this.switches) lightSwitch.refresh();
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
