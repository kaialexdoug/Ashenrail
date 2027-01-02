package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// The schedule of a train (see Schedule), which its driver opens from the train menu. On the left are its
// routes, with the button that lets it begin again after the last one; on the right the stops of the route
// that is selected. A click on a route's name, where the pointer is a pencil, lets one write another. Each
// stop has its station, chosen from all there are with the nearest first, and how long the train waits there.
// Routes can be taken over from another train as well (see ImportScreen). At the bottom is what the train is
// doing. It is run from the train menu (see SchedulePanel), which this one goes back to.
//
// What is changed here is the player's own until Save is pressed: then the server gets it.
public class ScheduleScreen extends Screen {
    private static final ResourceLocation ICONS = new ResourceLocation(AshenRail.MODID, "textures/gui/schedule.png");
    private static final int PICTURE_WIDTH = 128, PICTURE_HEIGHT = 64;
    // on the picture: the little ones side by side, and under each how it looks with the pointer on it, and
    // when it can do nothing; the buttons of the bars, in the same way
    private static final int UP = 0, DOWN = 1, TRASH = 2, ICON_WIDTH = 11, ICON_HEIGHT = 12;
    private static final int PLUS_U = 36, LOOP_U = 50, LOOP_ON_U = 64, IMPORT_U = 96, KNOB = 14;

    private static final int WIDTH = 392, HEIGHT = 218;
    private static final int TITLE_Y = 7, BAR_Y = 19, LIST_Y = 36, ROW = 16, ROWS = 9, BOTTOM_Y = 190;
    private static final int ROUTES_X = 8, ROUTES_WIDTH = 140, STOPS_X = 153, STOPS_WIDTH = 231, ROLL = 7;
    private static final int STRIPE = 6, WAIT_WIDTH = 28, SECONDS_WIDTH = 9;
    private static final int BUTTON_WIDTH = 64;

    // the list of stations that drops down
    private static final int OPTION = 12, MOST_OPTIONS = 8;

    static final int WHITE = 0xFFFFFF, FAINT = 0xA0A0A0;
    private static final int GONE = 0xFF6060;
    static final int LIST_BACK = 0xFF2B2B2B, ROW_BACK = 0xFF5B5B5B, ROW_EDGE = 0xFF787878;
    static final int CHOSEN_BACK = 0xFFA8841A, CHOSEN_EDGE = 0xFFFFDC4A;
    private static final int STRIPE_DARK = 0xFF1E1E1E, STRIPE_LIT = 0xFF4FC456;

    private static final Component ROUTES = Component.translatable("gui.ashenrail.schedule.routes");
    private static final Component STOPS = Component.translatable("gui.ashenrail.schedule.stops");
    private static final Component NO_ROUTES = Component.translatable("gui.ashenrail.schedule.no_routes");
    private static final Component NO_STOPS = Component.translatable("gui.ashenrail.schedule.no_stops");
    private static final Component CHOOSE = Component.translatable("gui.ashenrail.schedule.choose");
    private static final Component SECONDS = Component.translatable("gui.ashenrail.schedule.seconds");

    private final Schedule schedule;

    // what the server says of the train
    private Component status;
    private UUID heading;
    private int asked = 0;

    private final Roll routes = new Roll(ROUTES_X, ROUTES_WIDTH), stops = new Roll(STOPS_X, STOPS_WIDTH);
    private Schedule.Route selected = null;
    private int left, top;

    // the one box for writing, and what is written in it: the name of a route, or how long it waits at a stop
    private EditBox box;
    private Schedule.Route naming = null;
    private Schedule.Stop timing = null;

    // the stop whose list of stations is open
    private Schedule.Stop choosing = null;
    private List<Option> options = List.of();
    private int optionsRolled = 0;

    ScheduleScreen(ScheduleMessage message) {
        super(Component.translatable("gui.ashenrail.schedule"));
        this.schedule = Schedule.fromTag(message.schedule());
        this.hear(message);
        if (!this.schedule.routes.isEmpty()) this.selected = this.schedule.routes.get(0);
    }

    static void receive(ScheduleMessage message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (message.schedule() != null) {
            minecraft.setScreen(new ScheduleScreen(message));
            // (the train menu is shut, and the player has only their own things open)
            if (minecraft.player != null) minecraft.player.containerMenu = minecraft.player.inventoryMenu;
        } else if (minecraft.screen instanceof ScheduleScreen screen) {
            screen.hear(message);
        }
    }

    private void hear(ScheduleMessage message) {
        this.status = message.status();
        this.heading = message.heading();
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        this.finishWriting();
        this.choosing = null;

        int right = this.left + WIDTH - 8;
        this.addRenderableWidget(Button.builder(Component.translatable("gui.ashenrail.station.save"), pressed -> this.save())
                .bounds(right - BUTTON_WIDTH, this.top + BOTTOM_Y, BUTTON_WIDTH, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, pressed -> this.backToMenu())
                .bounds(right - 2 * BUTTON_WIDTH - 4, this.top + BOTTOM_Y, BUTTON_WIDTH, 20).build());

        this.box = new EditBox(this.font, 0, 0, 10, 10, Component.empty());
        this.box.setBordered(false);
        this.box.visible = false;
    }

    private void save() {
        this.finishWriting();
        NetworkPacket.CHANNEL.sendToServer(new ScheduleRequest(ScheduleRequest.What.SAVE, this.schedule.toTag()));
        this.backToMenu();
    }

    // (the server opens the train menu, in place of this one)
    private void backToMenu() {
        NetworkPacket.CHANNEL.sendToServer(new TrainMenuRequest());
    }

    // how many more routes there is room for, and those that ImportScreen brings
    int room() {
        return Schedule.MOST_ROUTES - this.schedule.routes.size();
    }

    void add(List<Schedule.Route> routes) {
        int first = this.schedule.routes.size();
        for (Schedule.Route route : routes) this.schedule.routes.add(route.copy());
        this.selected = this.schedule.routes.get(first);
        this.stops.rolled = 0;
        this.routes.showRow(this.schedule.routes.size() - 1, this.schedule.routes.size());
        this.routes.showRow(first, this.schedule.routes.size());
    }

    @Override
    public void removed() {
        this.finishWriting();
        PencilCursor.show(ICONS, false);
    }

    @Override
    public void tick() {
        this.box.tick();
        if (this.minecraft.player == null || !(this.minecraft.player.getVehicle() instanceof TrainCar car) || !car.isDriver(this.minecraft.player)) {
            this.onClose();
        } else if (++this.asked % 10 == 0) {
            NetworkPacket.CHANNEL.sendToServer(new ScheduleRequest(ScheduleRequest.What.LOOK));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- the two lists ----------------------------------------------------------------------------

    // one of the lists: where it is on the panel, and how many rows it is rolled down by
    private static final class Roll {
        final int x, width;
        int rolled = 0;
        boolean dragged = false;

        Roll(int x, int width) {
            this.x = x;
            this.width = width;
        }

        int rowWidth() {
            return this.width - ROLL;
        }

        void roll(int rows, int size) {
            this.rolled = Math.max(0, Math.min(Math.max(0, size - ROWS), this.rolled + rows));
        }

        // so that this row can be seen
        void showRow(int row, int size) {
            if (row < this.rolled) this.rolled = row;
            if (row >= this.rolled + ROWS) this.rolled = row - ROWS + 1;
            this.roll(0, size);
        }
    }

    private List<Schedule.Stop> shownStops() {
        return this.selected == null ? List.of() : this.selected.stops;
    }

    // the row of a list that the pointer is on, or -1
    private int rowAt(Roll list, int size, double mouseX, double mouseY) {
        double x = mouseX - this.left - list.x, y = mouseY - this.top - LIST_Y;
        if (x < 0 || x >= list.rowWidth() || y < 0 || y >= ROWS * ROW) return -1;
        int row = (int) y / ROW + list.rolled;
        return row < size ? row : -1;
    }

    // which of the three little pictures of a row the pointer is on, or -1
    private int iconAt(Roll list, double mouseX, double mouseY) {
        double x = mouseX - this.left - list.x - iconsX(list), y = (mouseY - this.top - LIST_Y) % ROW - 2;
        return x < 0 || x >= 3 * ICON_WIDTH || y < 0 || y >= ICON_HEIGHT ? -1 : (int) x / ICON_WIDTH;
    }

    private static int iconsX(Roll list) {
        return list.rowWidth() - 3 * ICON_WIDTH - 2;
    }

    private static boolean canPress(int icon, int row, int size) {
        return icon == UP ? row > 0 : icon == DOWN ? row < size - 1 : icon == TRASH;
    }

    private static <T> void press(List<T> list, int icon, int row) {
        if (icon == TRASH) list.remove(row);
        else Collections.swap(list, row, icon == UP ? row - 1 : row + 1);
    }

    // ---- drawing ----------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        // (the list that drops down lies over everything: nothing under it knows of the pointer)
        boolean covered = this.choosing != null;
        int overX = covered ? -1000 : mouseX, overY = covered ? -1000 : mouseY;

        MenuPanel.window(graphics, this.left, this.top, WIDTH, HEIGHT);
        graphics.drawString(this.font, this.title, this.left + 8, this.top + TITLE_Y, MenuPanel.WRITING, false);
        this.drawBars(graphics, overX, overY);
        this.drawRoutes(graphics, overX, overY);
        this.drawStops(graphics, overX, overY);

        int room = WIDTH - 16 - 2 * BUTTON_WIDTH - 4 - 6;
        FittedText.draw(graphics, this.font, this.status, this.left + 8, this.top + BOTTOM_Y + 6, room, false, MenuPanel.WRITING);

        super.render(graphics, overX, overY, partialTicks);
        if (this.box.visible) this.box.render(graphics, mouseX, mouseY, partialTicks);
        if (covered) this.drawOptions(graphics, mouseX, mouseY);
        else this.drawTooltip(graphics, mouseX, mouseY);

        PencilCursor.show(ICONS, this.nameAt(overX, overY) != null);
    }

    private void drawBars(GuiGraphics graphics, int mouseX, int mouseY) {
        int y = this.top + BAR_Y;
        graphics.drawString(this.font, ROUTES, this.left + ROUTES_X, y + 4, MenuPanel.WRITING, false);
        this.drawKnob(graphics, LOOP_X, this.schedule.loop ? LOOP_ON_U : LOOP_U, true, mouseX, mouseY);
        this.drawKnob(graphics, ADD_ROUTE_X, PLUS_U, this.canAddRoute(), mouseX, mouseY);
        this.drawKnob(graphics, IMPORT_X, IMPORT_U, this.canAddRoute(), mouseX, mouseY);

        Component of = this.selected == null ? STOPS : Component.translatable("gui.ashenrail.schedule.stops_of", this.selected.name);
        FittedText.draw(graphics, this.font, of, this.left + STOPS_X, y + 4, STOPS_WIDTH - KNOB - 4, false, MenuPanel.WRITING);
        this.drawKnob(graphics, ADD_STOP_X, PLUS_U, this.canAddStop(), mouseX, mouseY);
    }

    // where the buttons of the bars are on the panel
    private static final int ADD_ROUTE_X = ROUTES_X + ROUTES_WIDTH - KNOB, LOOP_X = ADD_ROUTE_X - KNOB - 2, IMPORT_X = LOOP_X - KNOB - 2,
            ADD_STOP_X = STOPS_X + STOPS_WIDTH - KNOB;

    private boolean isOnKnob(int x, double mouseX, double mouseY) {
        return mouseX >= this.left + x && mouseX < this.left + x + KNOB && mouseY >= this.top + BAR_Y && mouseY < this.top + BAR_Y + KNOB;
    }

    private void drawKnob(GuiGraphics graphics, int x, int u, boolean active, int mouseX, int mouseY) {
        int looks = !active ? 2 : this.isOnKnob(x, mouseX, mouseY) ? 1 : 0;
        graphics.blit(ICONS, this.left + x, this.top + BAR_Y, u, looks * KNOB, KNOB, KNOB, PICTURE_WIDTH, PICTURE_HEIGHT);
    }

    private boolean canAddRoute() {
        return this.room() > 0;
    }

    private boolean canAddStop() {
        return this.selected != null && this.selected.stops.size() < Schedule.MOST_STOPS;
    }

    // the back of a list, its rows, their little pictures, and the bar to roll it with
    private void drawList(GuiGraphics graphics, Roll list, int size, int chosen, Set<Integer> lit, Component empty, int mouseX, int mouseY) {
        int x = this.left + list.x, y = this.top + LIST_Y, width = list.rowWidth();
        MenuPanel.sunk(graphics, x - 1, y - 1, list.width + 2, ROWS * ROW + 2, LIST_BACK);
        if (size == 0) graphics.drawCenteredString(this.font, empty, x + width / 2, y + ROWS * ROW / 2 - 4, FAINT);

        int over = this.rowAt(list, size, mouseX, mouseY);
        for (int i = 0; i < ROWS && i + list.rolled < size; i++) {
            int row = i + list.rolled, rowY = y + i * ROW;
            graphics.fill(x, rowY, x + width, rowY + ROW - 1, row == chosen ? CHOSEN_BACK : ROW_BACK);
            graphics.fill(x, rowY, x + width, rowY + 1, row == chosen ? CHOSEN_EDGE : ROW_EDGE);
            graphics.fill(x + 1, rowY + 2, x + 4, rowY + ROW - 2, lit.contains(row) ? STRIPE_LIT : STRIPE_DARK);

            int pointed = row == over ? this.iconAt(list, mouseX, mouseY) : -1;
            for (int icon = UP; icon <= TRASH; icon++) {
                int looks = !canPress(icon, row, size) ? 2 : icon == pointed ? 1 : 0;
                graphics.blit(ICONS, x + iconsX(list) + icon * ICON_WIDTH, rowY + 2, icon * ICON_WIDTH, looks * ICON_HEIGHT, ICON_WIDTH, ICON_HEIGHT,
                        PICTURE_WIDTH, PICTURE_HEIGHT);
            }
        }

        if (size > ROWS) {
            int tall = ROWS * ROW * ROWS / size, down = (ROWS * ROW - tall) * list.rolled / (size - ROWS);
            graphics.fill(x + width + 1, y + down, x + list.width, y + down + tall, 0xFF8B8B8B);
            graphics.fill(x + width + 1, y + down, x + list.width - 1, y + down + tall - 1, 0xFFC6C6C6);
        }
    }

    private void drawRoutes(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Schedule.Route> all = this.schedule.routes;
        Set<Integer> lit = new HashSet<>();
        for (int i = 0; i < all.size(); i++) {
            for (Schedule.Stop one : all.get(i).stops) if (one.key.equals(this.heading)) lit.add(i);
        }
        this.drawList(graphics, this.routes, all.size(), all.indexOf(this.selected), lit, NO_ROUTES, mouseX, mouseY);

        for (int i = 0; i < ROWS && i + this.routes.rolled < all.size(); i++) {
            Schedule.Route route = all.get(i + this.routes.rolled);
            if (route == this.naming) continue;
            FittedText.draw(graphics, this.font, Component.literal(route.name), this.left + ROUTES_X + STRIPE, this.top + LIST_Y + i * ROW + 4,
                    nameRoom(), false, WHITE);
        }
        this.placeBox();
    }

    private static int nameRoom() {
        return ROUTES_WIDTH - ROLL - STRIPE - 3 * ICON_WIDTH - 6;
    }

    // the places on a stop's row: the box with its station, and the one with how long it waits
    private static final int WAIT_X = STOPS_WIDTH - ROLL - 3 * ICON_WIDTH - 5 - SECONDS_WIDTH - WAIT_WIDTH;
    private static final int CHOICE_WIDTH = WAIT_X - STRIPE - 3;

    private void drawStops(GuiGraphics graphics, int mouseX, int mouseY) {
        List<Schedule.Stop> all = this.shownStops();
        Set<Integer> lit = new HashSet<>();
        for (int i = 0; i < all.size(); i++) if (all.get(i).key.equals(this.heading)) lit.add(i);
        this.drawList(graphics, this.stops, all.size(), -1, lit, this.selected == null ? Component.empty() : NO_STOPS, mouseX, mouseY);

        int over = this.rowAt(this.stops, all.size(), mouseX, mouseY);
        for (int i = 0; i < ROWS && i + this.stops.rolled < all.size(); i++) {
            int row = i + this.stops.rolled, x = this.left + STOPS_X, y = this.top + LIST_Y + i * ROW;
            Schedule.Stop one = all.get(row);

            boolean onChoice = row == over && this.isOnChoice(mouseX);
            MenuPanel.sunk(graphics, x + STRIPE, y + 2, CHOICE_WIDTH, ROW - 4, onChoice || one == this.choosing ? 0xFF4A5A86 : 0xFF3A3A3A);
            List<Station> plates = one.plates(ClientStations.here());
            Component says = !one.isChosen() ? CHOOSE : plates.isEmpty() ? Component.translatable("gui.ashenrail.schedule.gone", one.name) : one.title(plates);
            FittedText.draw(graphics, this.font, says, x + STRIPE + 3, y + 4, CHOICE_WIDTH - 14, false, !one.isChosen() ? FAINT : plates.isEmpty() ? GONE : WHITE);
            // (an arrow that points down)
            int arrow = x + STRIPE + CHOICE_WIDTH - 9;
            for (int k = 0; k < 3; k++) graphics.fill(arrow + k, y + 6 + k, arrow + 6 - k, y + 7 + k, 0xFFFFFFFF);

            MenuPanel.sunk(graphics, x + WAIT_X, y + 2, WAIT_WIDTH, ROW - 4, row == over && this.isOnWait(mouseX) ? 0xFF4A5A86 : 0xFF1E1E1E);
            if (one != this.timing) graphics.drawString(this.font, Integer.toString(one.wait), x + WAIT_X + 3, y + 4, WHITE, false);
            graphics.drawString(this.font, SECONDS, x + WAIT_X + WAIT_WIDTH + 2, y + 4, WHITE, false);
        }
        this.placeBox();
    }

    private boolean isOnChoice(double mouseX) {
        double x = mouseX - this.left - STOPS_X;
        return x >= STRIPE && x < STRIPE + CHOICE_WIDTH;
    }

    private boolean isOnWait(double mouseX) {
        double x = mouseX - this.left - STOPS_X;
        return x >= WAIT_X && x < WAIT_X + WAIT_WIDTH;
    }

    private void drawTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        String says = this.isOnKnob(ADD_ROUTE_X, mouseX, mouseY) ? "add_route" : this.isOnKnob(ADD_STOP_X, mouseX, mouseY) ? "add_stop"
                : this.isOnKnob(IMPORT_X, mouseX, mouseY) ? "import"
                : this.isOnKnob(LOOP_X, mouseX, mouseY) ? this.schedule.loop ? "loop.on" : "loop.off" : null;
        int row = this.rowAt(this.stops, this.shownStops().size(), mouseX, mouseY);
        if (row >= 0 && this.isOnWait(mouseX)) says = "wait";
        if (says != null) graphics.renderTooltip(this.font, Component.translatable("gui.ashenrail.schedule." + says), mouseX, mouseY);
    }

    // ---- writing ----------------------------------------------------------------------------------

    // the route whose name the pointer is on
    private Schedule.Route nameAt(double mouseX, double mouseY) {
        int row = this.rowAt(this.routes, this.schedule.routes.size(), mouseX, mouseY);
        if (row < 0) return null;
        Schedule.Route route = this.schedule.routes.get(row);
        double x = mouseX - this.left - ROUTES_X - STRIPE;
        int wide = route == this.naming ? nameRoom() : Math.max(12, Math.min(nameRoom(), this.font.width(route.name)));
        return x >= 0 && x < wide ? route : null;
    }

    private void write(Schedule.Route route, Schedule.Stop stop) {
        this.finishWriting();
        this.naming = route;
        this.timing = stop;
        this.box.setMaxLength(route != null ? Schedule.NAME_LENGTH : 4);
        this.box.setFilter(text -> route != null || text.chars().allMatch(c -> c >= '0' && c <= '9'));
        this.box.setWidth(route != null ? nameRoom() : WAIT_WIDTH - 4);
        this.box.setValue(route != null ? route.name : Integer.toString(stop.wait));
        this.box.moveCursorToEnd();
        this.box.setHighlightPos(0);
        this.box.setFocused(true);
        this.placeBox();
    }

    // puts the box where the row is that is written in. It is not seen while that is rolled out of the list.
    private void placeBox() {
        Roll list = this.naming != null ? this.routes : this.stops;
        int row = this.naming != null ? this.schedule.routes.indexOf(this.naming) : this.timing != null ? this.shownStops().indexOf(this.timing) : -1;
        this.box.visible = row >= list.rolled && row < list.rolled + ROWS && row >= 0;
        this.box.setX(this.left + list.x + (this.naming != null ? STRIPE : WAIT_X + 3));
        this.box.setY(this.top + LIST_Y + (row - list.rolled) * ROW + 4);
    }

    private void finishWriting() {
        if (this.naming != null) {
            String name = this.box.getValue().strip();
            if (!name.isEmpty() && !name.equals(this.naming.name)) {
                this.naming.name = name;
            }
        } else if (this.timing != null && !this.box.getValue().isEmpty()) {
            int wait = Math.min(Schedule.LONGEST_WAIT, Integer.parseInt(this.box.getValue()));
            if (wait != this.timing.wait) {
                this.timing.wait = wait;
            }
        }
        this.naming = null;
        this.timing = null;
        if (this.box != null) this.box.visible = false;
    }

    // ---- the stations to choose from ---------------------------------------------------------------

    // one line of the list that drops down: a station, or any platform of one
    private record Option(Station station, boolean any, double distance) {
        Component title() {
            return this.any ? Schedule.anyPlatform(this.station.name()) : this.station.title();
        }
    }

    private void choose(Schedule.Stop stop) {
        this.choosing = stop;
        this.optionsRolled = 0;
        this.options = new ArrayList<>();

        Vec3 here = this.minecraft.player.position();
        List<Station> near = new ArrayList<>(ClientStations.here());
        near.sort(Comparator.comparingDouble(station -> station.place().distanceToSqr(here)));
        Set<String> withAny = new HashSet<>();
        for (Station station : near) {
            double distance = station.place().distanceTo(here);
            // (as near as the nearest of its platforms, and above that)
            if (station.platforms() && withAny.add(station.name())) this.options.add(new Option(station, true, distance));
            this.options.add(new Option(station, false, distance));
        }
    }

    private int optionRows() {
        return Math.max(1, Math.min(MOST_OPTIONS, this.options.size()));
    }

    private int optionsX() {
        return this.left + STOPS_X + STRIPE;
    }

    // under the stop's own box, or over it if there is no room
    private int optionsY() {
        int row = this.shownStops().indexOf(this.choosing) - this.stops.rolled, y = this.top + LIST_Y + row * ROW + ROW - 2, tall = this.optionRows() * OPTION + 2;
        return y + tall <= this.top + HEIGHT - 3 ? y : y - ROW + 4 - tall;
    }

    private int optionAt(double mouseX, double mouseY) {
        double x = mouseX - this.optionsX(), y = mouseY - this.optionsY() - 1;
        if (x < 0 || x >= CHOICE_WIDTH || y < 0 || y >= this.optionRows() * OPTION) return -1;
        int option = (int) y / OPTION + this.optionsRolled;
        return option < this.options.size() ? option : -1;
    }

    private void drawOptions(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = this.optionsX(), y = this.optionsY(), tall = this.optionRows() * OPTION + 2;
        graphics.pose().pushPose();
        graphics.pose().translate(0.0f, 0.0f, 300.0f);
        graphics.fill(x - 1, y - 1, x + CHOICE_WIDTH + 1, y + tall + 1, 0xFF000000);
        graphics.fill(x, y, x + CHOICE_WIDTH, y + tall, 0xFF3A3A3A);
        if (this.options.isEmpty()) graphics.drawString(this.font, NO_STOPS, x + 3, y + 3, FAINT, false);

        int over = this.optionAt(mouseX, mouseY), roll = this.options.size() > MOST_OPTIONS ? 4 : 0;
        ClientConfig.DistanceUnit unit = ClientConfig.DISTANCE_UNIT.get();
        for (int i = 0; i < MOST_OPTIONS && i + this.optionsRolled < this.options.size(); i++) {
            Option option = this.options.get(i + this.optionsRolled);
            int lineY = y + 1 + i * OPTION;
            if (i + this.optionsRolled == over) graphics.fill(x, lineY, x + CHOICE_WIDTH - roll, lineY + OPTION, 0xFF4A5A86);
            Component far = Component.translatable("gui.ashenrail.schedule.away." + unit.id, Math.round(option.distance * unit.perMeter));
            int farX = x + CHOICE_WIDTH - roll - 3 - this.font.width(far);
            graphics.drawString(this.font, far, farX, lineY + 2, FAINT, false);
            FittedText.draw(graphics, this.font, option.title(), x + 3, lineY + 2, farX - x - 7, false, WHITE);
        }
        if (roll > 0) {
            int room = MOST_OPTIONS * OPTION, bar = room * MOST_OPTIONS / this.options.size();
            int down = (room - bar) * this.optionsRolled / (this.options.size() - MOST_OPTIONS);
            graphics.fill(x + CHOICE_WIDTH - 3, y + 1 + down, x + CHOICE_WIDTH, y + 1 + down + bar, 0xFFC6C6C6);
        }
        graphics.pose().popPose();
    }

    // ---- the mouse and the keys --------------------------------------------------------------------

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);

        if (this.choosing != null) {
            int option = this.optionAt(mouseX, mouseY);
            if (option >= 0) {
                this.choosing.choose(this.options.get(option).station, this.options.get(option).any);
                this.click();
            }
            this.choosing = null;
            return true;
        }

        if (this.box.visible && this.box.isMouseOver(mouseX, mouseY)) return this.box.mouseClicked(mouseX, mouseY, button);
        this.finishWriting();

        if (this.isOnKnob(LOOP_X, mouseX, mouseY)) {
            this.schedule.loop = !this.schedule.loop;
            this.click();
            return true;
        }
        if (this.isOnKnob(ADD_ROUTE_X, mouseX, mouseY) && this.canAddRoute()) {
            this.addRoute();
            return true;
        }
        if (this.isOnKnob(IMPORT_X, mouseX, mouseY) && this.canAddRoute()) {
            this.click();
            this.minecraft.setScreen(new ImportScreen(this));
            NetworkPacket.CHANNEL.sendToServer(new ScheduleRequest(ScheduleRequest.What.TRAINS));
            return true;
        }
        if (this.isOnKnob(ADD_STOP_X, mouseX, mouseY) && this.canAddStop()) {
            this.addStop();
            return true;
        }
        if (this.clickRoute(mouseX, mouseY) || this.clickStop(mouseX, mouseY)) {
            this.click();
            return true;
        }
        for (Roll list : List.of(this.routes, this.stops)) {
            double x = mouseX - this.left - list.x - list.rowWidth(), y = mouseY - this.top - LIST_Y;
            if (x >= 0 && x < ROLL && y >= 0 && y < ROWS * ROW) {
                list.dragged = true;
                this.drag(list, mouseY);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void addRoute() {
        int number = this.schedule.routes.size() + 1;
        Schedule.Route route = new Schedule.Route(Component.translatable("gui.ashenrail.schedule.route", number).getString());
        this.schedule.routes.add(route);
        this.selected = route;
        this.stops.rolled = 0;
        this.click();
        this.routes.showRow(number - 1, number);
        // (its name can be written at once)
        this.write(route, null);
    }

    private void addStop() {
        Schedule.Stop stop = new Schedule.Stop();
        this.selected.stops.add(stop);
        this.click();
        this.stops.showRow(this.selected.stops.size() - 1, this.selected.stops.size());
        this.choose(stop);
    }

    private boolean clickRoute(double mouseX, double mouseY) {
        List<Schedule.Route> all = this.schedule.routes;
        int row = this.rowAt(this.routes, all.size(), mouseX, mouseY);
        if (row < 0) return false;

        Schedule.Route route = all.get(row);
        int icon = this.iconAt(this.routes, mouseX, mouseY);
        if (icon >= 0) {
            if (!canPress(icon, row, all.size())) return false;
            press(all, icon, row);
            if (icon == TRASH && route == this.selected) {
                this.selected = all.isEmpty() ? null : all.get(Math.min(row, all.size() - 1));
                this.stops.rolled = 0;
            }
            this.routes.roll(0, all.size());
            return true;
        }

        if (route != this.selected) this.stops.rolled = 0;
        this.selected = route;
        if (this.nameAt(mouseX, mouseY) == route) this.write(route, null);
        return true;
    }

    private boolean clickStop(double mouseX, double mouseY) {
        List<Schedule.Stop> all = this.shownStops();
        int row = this.rowAt(this.stops, all.size(), mouseX, mouseY);
        if (row < 0) return false;

        int icon = this.iconAt(this.stops, mouseX, mouseY);
        if (icon >= 0) {
            if (!canPress(icon, row, all.size())) return false;
            press(all, icon, row);
            this.stops.roll(0, all.size());
        } else if (this.isOnChoice(mouseX)) {
            this.choose(all.get(row));
        } else if (this.isOnWait(mouseX)) {
            this.write(null, all.get(row));
        } else {
            return false;
        }
        return true;
    }

    private int size(Roll list) {
        return list == this.routes ? this.schedule.routes.size() : this.shownStops().size();
    }

    private void drag(Roll list, double mouseY) {
        int size = this.size(list);
        if (size <= ROWS) return;
        double tall = ROWS * ROW * ROWS / (double) size;
        double down = (mouseY - this.top - LIST_Y - tall / 2.0d) / (ROWS * ROW - tall);
        list.rolled = 0;
        list.roll((int) Math.round(down * (size - ROWS)), size);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double movedX, double movedY) {
        for (Roll list : List.of(this.routes, this.stops)) {
            if (!list.dragged) continue;
            this.drag(list, mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, movedX, movedY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.routes.dragged = this.stops.dragged = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double by) {
        int rows = by > 0.0d ? -1 : 1;
        if (this.choosing != null) {
            this.optionsRolled = Math.max(0, Math.min(this.options.size() - this.optionRows(), this.optionsRolled + rows));
            return true;
        }
        Roll list = mouseX < this.left + STOPS_X ? this.routes : this.stops;
        list.roll(rows, this.size(list));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.choosing != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            this.choosing = null;
            return true;
        }
        if (this.naming != null || this.timing != null) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.finishWriting();
                return true;
            }
            return this.box.keyPressed(keyCode, scanCode, modifiers) || super.keyPressed(keyCode, scanCode, modifiers);
        }
        // the key that opened the train menu closes this one too
        if (ClientModEvents.MENU_KEY.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        if (this.naming != null || this.timing != null) return this.box.charTyped(letter, modifiers);
        return super.charTyped(letter, modifiers);
    }
}
