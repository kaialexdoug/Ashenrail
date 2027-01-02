package com.ashenlight.ashenrail;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.List;

// The settings of this mod, opened with the Config button in the game's Mods list. It shows
// what is in ClientConfig (config/ashenrail-client.toml) as buttons and sliders, laid out like
// Minecraft's own options. The settings are written when the screen is closed.
public class SettingsScreen extends Screen {
    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int ROW = 24;
    private static final int TOP = 40;

    private final Screen parent;
    // what has to be done to put every button and slider's value into the settings
    private final List<Runnable> savers = new ArrayList<>();
    private int placed = 0;

    public SettingsScreen(Screen parent) {
        super(Component.translatable("options.ashenrail.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.savers.clear();
        this.placed = 0;

        percent("engine_volume", ClientConfig.ENGINE_VOLUME);
        blocks("dull_radius", ClientConfig.DULL_RADIUS, 64.0d, 0.5d, "blocks");
        blocks("sharp_radius", ClientConfig.SHARP_RADIUS, 64.0d, 0.5d, "blocks");
        blocks("screech_min_speed", ClientConfig.SCREECH_MIN_SPEED, 8.0d, 0.1d, "blocks_per_second");
        percent("screech_volume", ClientConfig.SCREECH_VOLUME);
        blocks("spark_radius", ClientConfig.SPARK_RADIUS, 64.0d, 0.5d, "blocks");
        percent("spark_amount", ClientConfig.SPARK_AMOUNT);

        CycleButton<ClientConfig.SpeedUnit> unit = CycleButton
                .<ClientConfig.SpeedUnit>builder(value -> Component.literal(value.label))
                .withValues(ClientConfig.SpeedUnit.values())
                .withInitialValue(ClientConfig.SPEED_UNIT.get())
                .withTooltip(value -> Tooltip.create(Component.translatable("options.ashenrail.speed_unit.tooltip")))
                .create(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("options.ashenrail.speed_unit"));
        place(unit);
        this.savers.add(() -> ClientConfig.SPEED_UNIT.set(unit.getValue()));

        CycleButton<ClientConfig.DistanceUnit> distance = CycleButton
                .<ClientConfig.DistanceUnit>builder(value -> Component.translatable("options.ashenrail.distance_unit." + value.id))
                .withValues(ClientConfig.DistanceUnit.values())
                .withInitialValue(ClientConfig.DISTANCE_UNIT.get())
                .withTooltip(value -> Tooltip.create(Component.translatable("options.ashenrail.distance_unit.tooltip")))
                .create(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT, Component.translatable("options.ashenrail.distance_unit"));
        place(distance);
        this.savers.add(() -> ClientConfig.DISTANCE_UNIT.set(distance.getValue()));

        ForgeSlider cars = new ForgeSlider(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("options.ashenrail.max_train_cars"), Component.empty(),
                1.0d, CommonConfig.MOST_TRAIN_CARS, CommonConfig.MAX_TRAIN_CARS.get(), 1.0d, 0, true);
        cars.setTooltip(Tooltip.create(Component.translatable("options.ashenrail.max_train_cars.tooltip")));
        place(cars);
        this.savers.add(() -> CommonConfig.MAX_TRAIN_CARS.set(cars.getValueInt()));

        ForgeSlider curve = new ForgeSlider(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("options.ashenrail.curve_speed"), Component.translatable("options.ashenrail.kilometers_per_hour"),
                0.0d, CommonConfig.MOST_CURVE_SPEED, CommonConfig.CURVE_SPEED.get(), 1.0d, 0, true);
        curve.setTooltip(Tooltip.create(Component.translatable("options.ashenrail.curve_speed.tooltip")));
        place(curve);
        this.savers.add(() -> CommonConfig.CURVE_SPEED.set(curve.getValueInt()));

        int rows = (this.placed + 1) / 2;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.width / 2 - 100, Math.min(TOP + rows * ROW + 12, this.height - 28), 200, BUTTON_HEIGHT)
                .build());
    }

    // a slider from 0% to 200%
    private void percent(String name, ForgeConfigSpec.IntValue setting) {
        ForgeSlider slider = new ForgeSlider(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("options.ashenrail." + name), Component.translatable("options.ashenrail.percent"),
                0.0d, 200.0d, setting.get(), 5.0d, 0, true);
        slider.setTooltip(Tooltip.create(Component.translatable("options.ashenrail." + name + ".tooltip")));
        place(slider);
        this.savers.add(() -> setting.set(slider.getValueInt()));
    }

    // a slider for a distance or a speed, from 0 to `most`
    private void blocks(String name, ForgeConfigSpec.DoubleValue setting, double most, double step, String unit) {
        ForgeSlider slider = new ForgeSlider(nextX(), nextY(), BUTTON_WIDTH, BUTTON_HEIGHT,
                Component.translatable("options.ashenrail." + name), Component.translatable("options.ashenrail." + unit),
                0.0d, most, setting.get(), step, 1, true);
        slider.setTooltip(Tooltip.create(Component.translatable("options.ashenrail." + name + ".tooltip")));
        place(slider);
        // (rounded to the slider's own steps, so that 9.0 is not saved as 9.000000001)
        this.savers.add(() -> setting.set(Math.round(slider.getValue() / step) * step));
    }

    // buttons go in two columns, left to right and then down, like Minecraft's options
    private int nextX() {
        return this.width / 2 - 155 + (this.placed % 2) * 160;
    }

    private int nextY() {
        return TOP + (this.placed / 2) * ROW;
    }

    private void place(net.minecraft.client.gui.components.AbstractWidget widget) {
        this.addRenderableWidget(widget);
        this.placed++;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    // leaving the screen in any way (Done or Escape) keeps what was set
    @Override
    public void removed() {
        this.savers.forEach(Runnable::run);
        ClientConfig.SPEC.save();
        CommonConfig.SPEC.save();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }
}
