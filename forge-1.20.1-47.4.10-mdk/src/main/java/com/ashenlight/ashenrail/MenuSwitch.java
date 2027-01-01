package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Objects;

// A switch in a train menu: a button that says how something is set - "Power: On" - and sets it to
// the next setting when it is pressed. The power switch of the diesel and the electric locomotive
// and the light switches of the cars are ones like this.
//
// The server throws the switch, and tells every client, this one too, how it is really set. The
// button shows what was asked for right away, before the server has said so, but only for a short
// while: it always ends up at what the switch really is.
abstract class MenuSwitch {
    // for how many ticks at most a button shows what was asked for
    private static final int ASKED_FOR = 20;

    protected final TrainCar car;
    private final Component name;
    protected Button button;
    // what the button was last pressed to, until the server says the same (or does not)
    private Integer asked = null;
    private int askedTicks = 0;

    // what the button says and explains now
    private Component shown = null;
    private Component explained = null;

    protected MenuSwitch(TrainCar car, Component name) {
        this.car = car;
        this.name = name;
    }

    // how the switch is really set, as a number of the switch's own
    protected abstract int told();

    // the setting after this one (or, `backwards`, the one before), and asking the server for one
    protected abstract int next(int setting, boolean backwards);
    protected abstract void send(int setting);

    protected abstract Component settingName(int setting);

    // whether it can be pressed now, and what is written beside the pointer over it (null: nothing)
    protected abstract boolean isActive(int setting);
    protected abstract Component explanation(int setting);

    Button makeButton(int x, int y, int width, int height) {
        this.button = Button.builder(this.name, pressed -> this.press()).bounds(x, y, width, height).build();
        this.shown = null;
        this.explained = null;
        this.refresh();
        return this.button;
    }

    private int setting() {
        return this.asked != null ? this.asked : this.told();
    }

    private void press() {
        this.asked = this.next(this.setting(), Screen.hasShiftDown());
        this.askedTicks = ASKED_FOR;
        this.send(this.asked);
        this.refresh();
    }

    void tick() {
        if (this.asked != null && (--this.askedTicks <= 0 || this.told() == this.asked)) this.asked = null;
    }

    void refresh() {
        int setting = this.setting();
        Component says = CommonComponents.optionNameValue(this.name, this.settingName(setting));
        if (!says.equals(this.shown)) {
            this.shown = says;
            this.button.setMessage(says);
        }
        Component explanation = this.explanation(setting);
        if (!Objects.equals(explanation, this.explained)) {
            this.explained = explanation;
            this.button.setTooltip(explanation == null ? null : Tooltip.create(explanation));
        }
        this.button.active = this.isActive(setting);
    }

    // The power switch of a locomotive, the one that the power key throws. Only the driver can
    // press it, and only if the locomotive has what it needs to run; if not, it says what is missing.
    static final class Power extends MenuSwitch {
        private static final int OFF = 0, ON = 1;

        Power(TrainCar car) {
            super(car, Component.translatable("gui.ashenrail.train_menu.power"));
        }

        @Override
        protected int told() {
            return this.car.isPowered() ? ON : OFF;
        }

        @Override
        protected int next(int setting, boolean backwards) {
            return setting == ON ? OFF : ON;
        }

        @Override
        protected void send(int setting) {
            NetworkPacket.CHANNEL.sendToServer(new PowerRequest());
        }

        @Override
        protected Component settingName(int setting) {
            return Component.translatable((setting == ON ? LightMode.ON : LightMode.OFF).translationKey());
        }

        @Override
        protected boolean isActive(int setting) {
            return this.car.isDriver(Minecraft.getInstance().player) && (setting == ON || this.car.isSupplied());
        }

        @Override
        protected Component explanation(int setting) {
            return setting == ON || this.car.isSupplied() ? null : this.car.getNoPowerMessage();
        }
    }

    // A light switch: of one car, or of every car of its train at once.
    static final class Lights extends MenuSwitch {
        private static final Component MIXED = Component.translatable("gui.ashenrail.train_menu.lights.mixed");
        private static final Component NONE = Component.translatable("gui.ashenrail.train_menu.lights.none");
        private static final Component AUTO_TIP = Component.translatable("gui.ashenrail.train_menu.lights.auto.tooltip");

        // The settings it goes round when its button is pressed (and, with shift held, the other
        // way round).
        private static final LightMode[] ROUND = {LightMode.OFF, LightMode.ON, LightMode.AUTO};

        private final boolean wholeTrain;

        Lights(TrainCar car, Component name, boolean wholeTrain) {
            super(car, name);
            this.wholeTrain = wholeTrain;
        }

        // (for all cars: the setting they share, or that they differ, or that the train has no
        // lights at all)
        @Override
        protected int told() {
            return this.wholeTrain ? this.car.getTrainLights() : this.car.getInteriorLightMode().id();
        }

        // (a train whose cars are at different settings: all on first)
        @Override
        protected int next(int setting, boolean backwards) {
            for (int i = 0; i < ROUND.length; i++) {
                if (ROUND[i].id() == setting) return ROUND[(i + (backwards ? ROUND.length - 1 : 1)) % ROUND.length].id();
            }
            return (backwards ? LightMode.OFF : LightMode.ON).id();
        }

        @Override
        protected void send(int setting) {
            NetworkPacket.CHANNEL.sendToServer(new LightRequest(LightMode.byId(setting), this.wholeTrain));
        }

        @Override
        protected Component settingName(int setting) {
            if (setting == TrainCar.TRAIN_LIGHTS_MIXED) return MIXED;
            if (setting == TrainCar.TRAIN_LIGHTS_NONE) return NONE;
            return Component.translatable(LightMode.byId(setting).translationKey());
        }

        // a train with no lights in any car has no switch to set
        @Override
        protected boolean isActive(int setting) {
            return setting != TrainCar.TRAIN_LIGHTS_NONE;
        }

        @Override
        protected Component explanation(int setting) {
            return setting == LightMode.AUTO.id() ? AUTO_TIP : null;
        }
    }
}
