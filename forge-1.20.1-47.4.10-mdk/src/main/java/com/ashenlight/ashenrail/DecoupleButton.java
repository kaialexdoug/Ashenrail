package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

// A button of the train menu that lets go of the car coupled to the one its rider sits in: the car
// in front, or the one at the back. In front is the way the rider looks, and not the way the car
// points: someone who has turned round in their seat has the front of the car at their back.
// It can be pressed while there is a car there. Client only.
final class DecoupleButton {
    private final TrainCar car;
    private final boolean front;
    private final Tooltip lets, none;
    private Button button;

    DecoupleButton(TrainCar car, boolean front) {
        this.car = car;
        this.front = front;
        String end = "gui.ashenrail.train_menu.decouple." + (front ? "front" : "back");
        this.lets = Tooltip.create(Component.translatable(end + ".tooltip"));
        this.none = Tooltip.create(Component.translatable(end + ".none"));
    }

    Button makeButton(int x, int y, int width, int height) {
        Component name = Component.translatable("gui.ashenrail.train_menu.decouple." + (this.front ? "front" : "back"));
        this.button = Button.builder(name, pressed -> NetworkPacket.CHANNEL.sendToServer(new DecoupleRequest(this.isAtNose())))
                .bounds(x, y, width, height).build();
        this.refresh();
        return this.button;
    }

    void refresh() {
        boolean coupled = this.car.getCoupledCar(this.isAtNose()) != null;
        if (this.button.active != coupled || this.button.getTooltip() == null) this.button.setTooltip(coupled ? this.lets : this.none);
        this.button.active = coupled;
    }

    // whether the end of the car that this button is for, as its rider looks now, is its nose
    private boolean isAtNose() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean looksAhead = player == null || Math.abs(Mth.wrapDegrees(player.getYRot() - this.car.getYRot())) <= 90.0f;
        return looksAhead == this.front;
    }
}
