package com.ashenlight.ashenrail;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

// The part of a locomotive's menu that is for the schedule of its train, on a small panel of its own beside
// it: the button that opens it (see ScheduleScreen), and those that run it, pause it, and set it back to its
// beginning. Only the driver can press them. Client only.
final class SchedulePanel {
    // how wide it is, with the gap between it and the menu
    static final int ROOM = 122;
    private static final int GAP = 2, WIDTH = ROOM - GAP, HEIGHT = 97, EDGE = 7;
    private static final int TITLE_Y = 7, BUTTON_Y = 19, BUTTON_HEIGHT = 16, BUTTON_STEP = 18;

    private static final Component TITLE = Component.translatable("gui.ashenrail.schedule");
    private static final Component EDIT = Component.translatable("gui.ashenrail.schedule.edit");
    private static final Component RUN = text("run", ChatFormatting.GREEN), RUNNING = text("running", ChatFormatting.GREEN);
    private static final Component PAUSE = text("pause", ChatFormatting.YELLOW), PAUSED = text("paused", ChatFormatting.YELLOW);
    private static final Component RESET = text("reset", ChatFormatting.RED);

    private final TrainCar car;
    private final ScheduleState schedule;
    private final int x, y;
    private final Button edit, run, pause, reset;

    // x, y: the top right corner of the menu. add: takes its buttons
    SchedulePanel(TrainCar car, ScheduleState schedule, int x, int y, Consumer<AbstractWidget> add) {
        this.car = car;
        this.schedule = schedule;
        this.x = x + GAP;
        this.y = y;
        // (for the first, the server shuts the train menu, and opens the other)
        this.edit = this.button(0, EDIT, ScheduleRequest.What.OPEN, add);
        this.run = this.button(1, RUN, ScheduleRequest.What.RUN, add);
        this.pause = this.button(2, PAUSE, ScheduleRequest.What.PAUSE, add);
        this.reset = this.button(3, RESET, ScheduleRequest.What.RESET, add);
        this.refresh();
    }

    private static Component text(String what, ChatFormatting colour) {
        return Component.translatable("gui.ashenrail.schedule." + what).withStyle(colour);
    }

    private Button button(int row, Component says, ScheduleRequest.What asks, Consumer<AbstractWidget> add) {
        Button button = Button.builder(says, pressed -> NetworkPacket.CHANNEL.sendToServer(new ScheduleRequest(asks)))
                .bounds(this.x + EDGE, this.y + BUTTON_Y + row * BUTTON_STEP, WIDTH - 2 * EDGE, BUTTON_HEIGHT).build();
        add.accept(button);
        return button;
    }

    void refresh() {
        boolean driver = this.car.isDriver(Minecraft.getInstance().player);
        Autopilot.State state = this.schedule.state();
        boolean running = state == Autopilot.State.RUNNING, paused = state == Autopilot.State.PAUSED;
        this.edit.active = driver;
        this.run.active = driver && !running && !this.schedule.isEmpty();
        this.run.setMessage(running ? RUNNING : RUN);
        this.pause.active = driver && running;
        this.pause.setMessage(paused ? PAUSED : PAUSE);
        this.reset.active = driver && (running || paused);
    }

    void draw(GuiGraphics graphics) {
        MenuPanel.window(graphics, this.x, this.y, WIDTH, HEIGHT);
        graphics.drawString(Minecraft.getInstance().font, TITLE, this.x + EDGE, this.y + TITLE_Y, MenuPanel.WRITING, false);
    }

    boolean isOver(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + WIDTH && mouseY >= this.y && mouseY < this.y + HEIGHT;
    }
}
