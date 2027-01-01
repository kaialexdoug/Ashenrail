package com.ashenlight.ashenrail;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

// The slider for the speed limit in a locomotive's menu: from 5 km/h at the left to all that this
// locomotive can do at the right. Only whoever drives the locomotive can move it.
//
// As with the switches (see MenuSwitch), the server sets the limit and tells every client how it is; the
// slider shows what was asked for right away, but only for a short while.
//
// It says the speed in the unit that the driver's display does (see ClientConfig.SPEED_UNIT).
final class SpeedLimitSlider extends AbstractSliderButton {
    private static final Component EXPLANATION = Component.translatable("gui.ashenrail.train_menu.speed_limit.tooltip");
    // for how long it shows what was asked for, in milliseconds
    private static final long ASKED_FOR = 1000L;

    private final TrainCar car;
    private long askedUntil = 0L;
    // whether the mouse has hold of it
    private boolean held = false;

    SpeedLimitSlider(TrainCar car, int x, int y, int width, int height) {
        super(x, y, width, height, CommonComponents.EMPTY, 0.0d);
        this.car = car;
        this.setTooltip(Tooltip.create(EXPLANATION));
        this.refresh();
    }

    // called before the menu is drawn
    void refresh() {
        this.active = this.car.isDriver(Minecraft.getInstance().player);
        if (!this.held && Util.getMillis() >= this.askedUntil) {
            int limit = this.car.getSpeedLimit(), top = this.car.getTopSpeedKmh();
            this.value = Mth.clamp(((limit == 0 ? top : limit) - TrainCar.LEAST_SPEED_LIMIT) / (double) (top - TrainCar.LEAST_SPEED_LIMIT), 0.0d, 1.0d);
        }
        this.updateMessage();
    }

    // in km/h: whole ones
    private int limit() {
        return (int) Math.round(Mth.lerp(this.value, TrainCar.LEAST_SPEED_LIMIT, this.car.getTopSpeedKmh()));
    }

    @Override
    protected void applyValue() {
        this.askedUntil = Util.getMillis() + ASKED_FOR;
        NetworkPacket.CHANNEL.sendToServer(new SpeedLimitRequest(this.limit()));
    }

    @Override
    protected void updateMessage() {
        ClientConfig.SpeedUnit unit = ClientConfig.SPEED_UNIT.get();
        double speed = this.limit() / 3.6d * unit.perMeterPerSecond;
        String says = unit == ClientConfig.SpeedUnit.KILOMETERS_PER_HOUR ? Integer.toString(this.limit()) : String.format(Locale.ROOT, "%.1f", speed);
        this.setMessage(Component.translatable("gui.ashenrail.train_menu.speed_limit", says, unit.label));
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        this.held = true;
        super.onClick(mouseX, mouseY);
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        this.held = false;
        super.onRelease(mouseX, mouseY);
    }

    // The screen passes the mouse's pulling on to this while the slider is held. (A panel with places for
    // things in it keeps that to itself otherwise.)
    boolean pull(double mouseX, double mouseY, int button, double movedX, double movedY) {
        return this.held && this.mouseDragged(mouseX, mouseY, button, movedX, movedY);
    }

    // the mouse was let go of, wherever it is by now
    void letGo() {
        this.held = false;
    }
}
