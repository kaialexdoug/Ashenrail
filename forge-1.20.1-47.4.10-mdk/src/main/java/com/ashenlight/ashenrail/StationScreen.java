package com.ashenlight.ashenrail;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

// The menu of a station: its name, whether it has several platforms, and the number of this one. It comes up
// for a new station before that is there (see StationPrompt), and for an old one when its plate is clicked.
// Nothing happens to the station until Save is pressed.
public class StationScreen extends Screen {
    private static final int WIDTH = 180, HEIGHT = 134, LEFT = 9;
    private static final int TITLE_Y = 8, NAME_Y = 23, BOX_Y = 33, HINT_Y = 52, TICK_Y = 65, PLATFORM_Y = 83, BUTTONS_Y = 106;
    private static final int BUTTON_WIDTH = 78, NUMBER_WIDTH = 34;

    private static final Component NAME = Component.translatable("gui.ashenrail.station.name");
    private static final Component PLATFORMS = Component.translatable("gui.ashenrail.station.platforms");
    private static final Component PLATFORM = Component.translatable("gui.ashenrail.station.platform");
    private static final Component PLATFORM_TAKEN = Component.translatable("gui.ashenrail.station.platform_taken");
    private static final Component SAVE = Component.translatable("gui.ashenrail.station.save");

    private final Station station;
    private final boolean isNew;
    private EditBox name, number;
    private MenuPanel.TickBox platforms;
    private Button save;
    // whether the player has put the number there, and not this menu
    private boolean numbered;
    private boolean saved = false;
    private int left, top;

    public StationScreen(Station station, boolean isNew) {
        super(Component.translatable(isNew ? "gui.ashenrail.station.new" : "gui.ashenrail.station"));
        this.station = station;
        this.isNew = isNew;
        this.numbered = station.platforms();
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;

        // (when the window changes its size, what was written stays)
        boolean first = this.name == null;
        String written = first ? this.isNew ? Stations.freeName(ClientStations.here(), null, this.title.getString(), false) : this.station.name() : this.name.getValue();
        String digits = first ? Integer.toString(this.station.platform()) : this.number.getValue();
        boolean ticked = first ? this.station.platforms() : this.platforms.ticked;

        this.name = new EditBox(this.font, this.left + LEFT, this.top + BOX_Y, WIDTH - 2 * LEFT, 16, NAME);
        this.name.setMaxLength(Station.NAME_LENGTH);
        this.name.setValue(written);
        this.name.setResponder(now -> this.suggestNumber());
        this.addRenderableWidget(this.name);

        this.platforms = this.addRenderableWidget(new MenuPanel.TickBox(this.left + LEFT, this.top + TICK_Y, PLATFORMS, ticked, this::suggestNumber));

        int after = this.left + LEFT + this.font.width(PLATFORM) + 6;
        this.number = new EditBox(this.font, after, this.top + PLATFORM_Y, NUMBER_WIDTH, 14, PLATFORM);
        this.number.setMaxLength(3);
        this.number.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        this.number.setValue(digits);
        this.addRenderableWidget(this.number);

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, pressed -> this.onClose())
                .bounds(this.left + LEFT, this.top + BUTTONS_Y, BUTTON_WIDTH, 20).build());
        this.save = this.addRenderableWidget(Button.builder(SAVE, pressed -> this.save())
                .bounds(this.left + WIDTH - LEFT - BUTTON_WIDTH, this.top + BUTTONS_Y, BUTTON_WIDTH, 20).build());

        // (so that a new name can be written at once, over the one that is there)
        this.setInitialFocus(this.name);
        if (first && this.isNew) {
            this.name.moveCursorToEnd();
            this.name.setHighlightPos(0);
        }
        this.refresh();
    }

    private List<Station> others() {
        return ClientStations.here();
    }

    private String wanted() {
        return this.name.getValue().strip();
    }

    private int platform() {
        String digits = this.number.getValue();
        return digits.isEmpty() ? 0 : Integer.parseInt(digits);
    }

    // the first number that this station has no platform with, until the player writes one
    private void suggestNumber() {
        if (this.number == null || this.numbered) return;
        this.number.setValue(Integer.toString(Stations.freePlatform(this.others(), this.station.id(), this.wanted())));
    }

    private boolean isPlatformTaken() {
        return this.platforms.ticked && Stations.isPlatformTaken(this.others(), this.station.id(), this.wanted(), this.platform());
    }

    private void refresh() {
        this.number.visible = this.platforms.ticked;
        this.save.active = !this.wanted().isEmpty() && (!this.platforms.ticked || this.platform() > 0 && !this.isPlatformTaken());
    }

    private void save() {
        this.refresh();
        if (!this.save.active) return;
        Station named = this.station.with(this.wanted(), this.platforms.ticked, this.platforms.ticked ? this.platform() : 1);
        NetworkPacket.CHANNEL.sendToServer(new StationRequest(this.isNew ? StationRequest.What.ADD : StationRequest.What.CHANGE, named));
        this.saved = true;
        this.onClose();
    }

    @Override
    public void removed() {
        if (this.isNew) ClientStations.endDraft(this.saved);
    }

    @Override
    public void tick() {
        this.name.tick();
        this.number.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        this.refresh();
        MenuPanel.window(graphics, this.left, this.top, WIDTH, HEIGHT);
        graphics.drawString(this.font, this.title, this.left + LEFT, this.top + TITLE_Y, MenuPanel.WRITING, false);
        graphics.drawString(this.font, NAME, this.left + LEFT, this.top + NAME_Y, MenuPanel.WRITING, false);

        // the name that it gets instead, if there is another station with this one
        String wanted = this.wanted(), gets = Stations.freeName(this.others(), this.station.id(), wanted, this.platforms.ticked);
        if (!wanted.isEmpty() && !gets.equals(wanted)) {
            FittedText.draw(graphics, this.font, Component.translatable("gui.ashenrail.station.saves_as", gets), this.left + LEFT, this.top + HINT_Y,
                    WIDTH - 2 * LEFT, false, MenuPanel.FAINT);
        }
        if (this.platforms.ticked) {
            graphics.drawString(this.font, PLATFORM, this.left + LEFT, this.top + PLATFORM_Y + 3, MenuPanel.WRITING, false);
            if (this.isPlatformTaken()) {
                int x = this.number.getX() + NUMBER_WIDTH + 5;
                FittedText.draw(graphics, this.font, PLATFORM_TAKEN, x, this.top + PLATFORM_Y + 3, this.left + WIDTH - LEFT - x, false, MenuPanel.WARNING);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && (this.name.isFocused() || this.number.isFocused())) {
            this.save();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char letter, int modifiers) {
        boolean typed = super.charTyped(letter, modifiers);
        if (typed && this.number.isFocused()) this.numbered = true;
        return typed;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
