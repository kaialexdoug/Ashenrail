package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

// The button of a locomotive's menu that opens the schedule of its train (see ScheduleScreen). It is for the
// driver. Client only.
final class ScheduleButton {
    private ScheduleButton() {}

    static Button make(TrainCar car, int x, int y, int width, int height) {
        // (the server shuts the train menu, and opens the other)
        Button button = Button.builder(Component.translatable("gui.ashenrail.schedule"),
                pressed -> NetworkPacket.CHANNEL.sendToServer(new ScheduleRequest(ScheduleRequest.What.OPEN))).bounds(x, y, width, height).build();
        button.active = car.isDriver(Minecraft.getInstance().player);
        return button;
    }
}
