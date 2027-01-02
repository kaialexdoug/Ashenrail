package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

// Takes routes from the schedule of another train into the one that is open in ScheduleScreen, which it comes
// from and goes back to. First there is a list of all the trains, the nearest first, to choose one of: then
// all its routes can be taken, or the list of them opened, and some of them chosen. They are put after the
// routes that are there already, as copies: what is changed in one train's later does not change the other's.
public class ImportScreen extends Screen {
    private static final int WIDTH = 300, HEIGHT = 218;
    private static final int TITLE_Y = 7, LIST_X = 8, LIST_Y = 21, LIST_WIDTH = WIDTH - 2 * LIST_X, ROW = 16, ROWS = 10, ROLL = 7, BOTTOM_Y = 190;
    private static final int BUTTON_WIDTH = 80, BACK_WIDTH = 56;
    // where what is said of a train or a route ends: how many routes or stops it has, and how far away it is
    private static final int COUNT_END = LIST_WIDTH - ROLL - 58, AWAY_END = LIST_WIDTH - ROLL - 4;

    private static final Component NO_TRAINS = Component.translatable("gui.ashenrail.schedule.import.no_trains");
    private static final Component NO_ROUTES = Component.translatable("gui.ashenrail.schedule.no_routes");
    private static final Component TOO_MANY = Component.translatable("gui.ashenrail.schedule.import.too_many");

    private record Train(Component title, double distance, List<Schedule.Route> routes) {}

    private final ScheduleScreen schedule;
    private final List<Train> trains = new ArrayList<>();
    // whether the server has told of all of them
    private boolean complete = false;

    // the train that is chosen, whether its routes are listed now, and those of them that are chosen
    private Train from = null;
    private boolean choosing = false;
    private final List<Schedule.Route> chosen = new ArrayList<>();

    private Button select, all, take;
    private int left, top, rolled = 0;
    private boolean dragged = false;

    ImportScreen(ScheduleScreen schedule) {
        super(Component.translatable("gui.ashenrail.schedule.import"));
        this.schedule = schedule;
    }

    static void receive(TrainRoutesMessage message) {
        if (!(Minecraft.getInstance().screen instanceof ImportScreen screen) || screen.complete) return;
        if (message.schedule() != null) screen.trains.add(new Train(message.title(), message.distance(), Schedule.fromTag(message.schedule()).routes));
        screen.complete = screen.trains.size() >= message.trains();
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int right = this.left + WIDTH - 8, y = this.top + BOTTOM_Y;

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, pressed -> this.back()).bounds(this.left + 8, y, BACK_WIDTH, 20).build());
        this.all = this.addRenderableWidget(Button.builder(Component.translatable("gui.ashenrail.schedule.import.all"),
                pressed -> this.take(this.from.routes)).bounds(right - BUTTON_WIDTH, y, BUTTON_WIDTH, 20).build());
        this.select = this.addRenderableWidget(Button.builder(Component.translatable("gui.ashenrail.schedule.import.select"),
                pressed -> this.choose(true)).bounds(right - 2 * BUTTON_WIDTH - 4, y, BUTTON_WIDTH, 20).build());
        this.take = this.addRenderableWidget(Button.builder(Component.translatable("gui.ashenrail.schedule.import.take"),
                pressed -> this.take(this.chosen)).bounds(right - BUTTON_WIDTH, y, BUTTON_WIDTH, 20).build());
        this.refresh();
    }

    private void refresh() {
        int room = this.schedule.room();
        this.select.visible = this.all.visible = !this.choosing;
        this.take.visible = this.choosing;
        this.select.active = this.from != null;
        this.all.active = this.from != null && this.from.routes.size() <= room;
        this.take.active = !this.chosen.isEmpty() && this.chosen.size() <= room;
    }

    private void choose(boolean choosing) {
        this.choosing = choosing;
        this.chosen.clear();
        this.rolled = 0;
    }

    private void take(List<Schedule.Route> routes) {
        // (in the order that the other train has them in)
        this.schedule.add(this.from.routes.stream().filter(routes::contains).toList());
        this.minecraft.setScreen(this.schedule);
    }

    private void back() {
        if (this.choosing) this.choose(false);
        else this.minecraft.setScreen(this.schedule);
    }

    @Override
    public void onClose() {
        this.back();
    }

    // (the player may have been thrown off their train: then that one closes)
    @Override
    public void tick() {
        this.schedule.tick();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- the list ---------------------------------------------------------------------------------

    private int size() {
        return this.choosing ? this.from.routes.size() : this.trains.size();
    }

    private int rowAt(double mouseX, double mouseY) {
        double x = mouseX - this.left - LIST_X, y = mouseY - this.top - LIST_Y;
        if (x < 0 || x >= LIST_WIDTH - ROLL || y < 0 || y >= ROWS * ROW) return -1;
        int row = (int) y / ROW + this.rolled;
        return row < this.size() ? row : -1;
    }

    private void roll(int to) {
        this.rolled = Math.max(0, Math.min(Math.max(0, this.size() - ROWS), to));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        this.refresh();
        MenuPanel.window(graphics, this.left, this.top, WIDTH, HEIGHT);
        Component title = this.choosing ? Component.translatable("gui.ashenrail.schedule.import.routes_of", this.from.title) : this.title;
        int many = this.choosing ? this.chosen.size() : this.from == null ? 0 : this.from.routes.size();
        int warning = many > this.schedule.room() ? this.font.width(TOO_MANY) : 0;
        FittedText.draw(graphics, this.font, title, this.left + 8, this.top + TITLE_Y, WIDTH - 20 - warning, false, MenuPanel.WRITING);
        if (warning > 0) graphics.drawString(this.font, TOO_MANY, this.left + WIDTH - 8 - warning, this.top + TITLE_Y, MenuPanel.WARNING, false);

        int x = this.left + LIST_X, y = this.top + LIST_Y, size = this.size(), over = this.rowAt(mouseX, mouseY);
        MenuPanel.sunk(graphics, x - 1, y - 1, LIST_WIDTH + 2, ROWS * ROW + 2, ScheduleScreen.LIST_BACK);
        if (size == 0 && this.complete) graphics.drawCenteredString(this.font, NO_TRAINS, x + (LIST_WIDTH - ROLL) / 2, y + ROWS * ROW / 2 - 4, ScheduleScreen.FAINT);
        for (int i = 0; i < ROWS && i + this.rolled < size; i++) this.drawRow(graphics, i + this.rolled, x, y + i * ROW, i + this.rolled == over);

        if (size > ROWS) {
            int tall = ROWS * ROW * ROWS / size, down = (ROWS * ROW - tall) * this.rolled / (size - ROWS);
            graphics.fill(x + LIST_WIDTH - ROLL + 1, y + down, x + LIST_WIDTH, y + down + tall, 0xFF8B8B8B);
            graphics.fill(x + LIST_WIDTH - ROLL + 1, y + down, x + LIST_WIDTH - 1, y + down + tall - 1, 0xFFC6C6C6);
        }

        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    private void drawRow(GuiGraphics graphics, int row, int x, int y, boolean over) {
        Train train = this.choosing ? null : this.trains.get(row);
        Schedule.Route route = this.choosing ? this.from.routes.get(row) : null;
        boolean isChosen = this.choosing ? this.chosen.contains(route) : train == this.from, none = train != null && train.routes.isEmpty();

        int right = x + LIST_WIDTH - ROLL;
        graphics.fill(x, y, right, y + ROW - 1, isChosen ? ScheduleScreen.CHOSEN_BACK : none ? 0xFF3F3F3F : over ? 0xFF6E6E6E : ScheduleScreen.ROW_BACK);
        graphics.fill(x, y, right, y + 1, isChosen ? ScheduleScreen.CHOSEN_EDGE : none ? 0xFF4A4A4A : ScheduleScreen.ROW_EDGE);

        int colour = none ? 0x808080 : ScheduleScreen.WHITE, faint = none ? 0x808080 : isChosen ? ScheduleScreen.WHITE : 0xC8C8C8;
        Component count = none ? NO_ROUTES : this.choosing ? count("stops", route.stops.size()) : count("routes", train.routes.size());
        int countX = x + (this.choosing ? AWAY_END : COUNT_END) - this.font.width(count);
        graphics.drawString(this.font, count, countX, y + 4, faint, false);
        if (train != null) {
            ClientConfig.DistanceUnit unit = ClientConfig.DISTANCE_UNIT.get();
            Component away = Component.translatable("gui.ashenrail.schedule.away." + unit.id, Math.round(train.distance * unit.perMeter));
            graphics.drawString(this.font, away, x + AWAY_END - this.font.width(away), y + 4, faint, false);
        }
        FittedText.draw(graphics, this.font, train != null ? train.title : Component.literal(route.name), x + 5, y + 4, countX - x - 11, false, colour);
    }

    private static Component count(String what, int number) {
        return Component.translatable("gui.ashenrail.schedule.import." + what + (number == 1 ? ".one" : ""), number);
    }

    // ---- the mouse and the keys -------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int row = button == 0 ? this.rowAt(mouseX, mouseY) : -1;
        if (row >= 0 && (this.choosing || !this.trains.get(row).routes.isEmpty())) {
            if (!this.choosing) this.from = this.trains.get(row);
            else if (!this.chosen.remove(this.from.routes.get(row))) this.chosen.add(this.from.routes.get(row));
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        double x = mouseX - this.left - LIST_X - LIST_WIDTH + ROLL, y = mouseY - this.top - LIST_Y;
        if (button == 0 && x >= 0 && x < ROLL && y >= 0 && y < ROWS * ROW) {
            this.dragged = true;
            this.drag(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void drag(double mouseY) {
        int size = this.size();
        if (size <= ROWS) return;
        double tall = ROWS * ROW * ROWS / (double) size;
        this.roll((int) Math.round((mouseY - this.top - LIST_Y - tall / 2.0d) / (ROWS * ROW - tall) * (size - ROWS)));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double movedX, double movedY) {
        if (!this.dragged) return super.mouseDragged(mouseX, mouseY, button, movedX, movedY);
        this.drag(mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.dragged = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double by) {
        this.roll(this.rolled + (by > 0.0d ? -1 : 1));
        return true;
    }
}
