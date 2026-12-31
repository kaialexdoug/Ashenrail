package com.ashenlight.ashenrail;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.createmod.catnip.config.ui.ConfigScreen;
import net.createmod.catnip.config.ui.ConfigScreenList;
import net.createmod.catnip.config.ui.entries.EnumEntry;
import net.createmod.catnip.config.ui.entries.ValueEntry;
import net.createmod.catnip.gui.UIRenderHelper;
import net.createmod.catnip.gui.element.BoxElement;
import net.createmod.catnip.gui.element.DelegatedStencilElement;
import net.createmod.catnip.gui.element.TextStencilElement;
import net.createmod.catnip.gui.widget.BoxWidget;
import net.createmod.ponder.enums.PonderGuiTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;
import java.util.Locale;

// A switch row ("< value >") for Create's settings screens, drawn as one box. (Create's own,
// EnumEntry, draws a box behind each arrow and a thin bar between the two.) It is the row of
// the Train Sounds mod's settings: the arrows, the text and the height are as in Create's,
// the box runs from where Create's left box starts to where its right box ends, and the
// setting's name gets less of the row, so that a long choice ("Kilometers Per Hour") fits.
// Clicking the left half goes to the previous choice, the right half to the next.
//
// Only loaded when Create's Ponder library is installed: see CreateSettingsLook.
public class CreateSwitchEntry extends ValueEntry<Enum<?>> {

    // Create's numbers: the field starts 4 after the name and ends 44 before the row does (the
    // reset button is there); the text keeps 26 free at each end for the arrows, which are 16 wide
    private static final int GAP_BEFORE = 4, SPACE_AFTER = 44, ARROW_SPACE = 26, ARROW_SIZE = 16, HEIGHT = 16;

    private final TextStencilElement valueText;
    private final BoxWidget box;

    public CreateSwitchEntry(String label, ForgeConfigSpec.ConfigValue<Enum<?>> value, ForgeConfigSpec.ValueSpec spec) {
        super(label, value, spec);

        valueText = new TextStencilElement(Minecraft.getInstance().font, "YEP").centered(true, true);
        valueText.withElementRenderer((graphics, width, height, alpha) ->
                UIRenderHelper.angledGradient(graphics, 0, 0, height / 2, height, width, UIRenderHelper.COLOR_TEXT));

        box = new BoxWidget(0, 0, 2 * ARROW_SPACE + 32, HEIGHT);
        box.withCustomBackground(BoxElement.COLOR_BACKGROUND_FLAT);
        // both arrows are one picture, at the two ends of the box, coloured like the box's border
        DelegatedStencilElement arrows = new DelegatedStencilElement();
        arrows.withStencilRenderer((graphics, width, height, alpha) -> {
            PonderGuiTextures.ICON_CONFIG_PREV.render(graphics, 0, 0);
            PonderGuiTextures.ICON_CONFIG_NEXT.render(graphics, width - ARROW_SIZE, 0);
        });
        arrows.withElementRenderer(BoxWidget.gradientFactory.apply(box));
        box.showingElement(arrows);
        box.withCallback((mouseX, mouseY) -> cycleValue(mouseX < box.getX() + box.getWidth() / 2 ? -1 : 1));
        listeners.add(box);

        onReset();
    }

    // Create gives a setting's name 40 % of the row and 30 more: this row's needs less
    @Override
    protected int getLabelWidth(int totalWidth) {
        return (int) (totalWidth * 0.25f) + 25;
    }

    protected void cycleValue(int direction) {
        Enum<?> current = getValue();
        Enum<?>[] choices = current.getDeclaringClass().getEnumConstants();
        setValue(choices[Math.floorMod(current.ordinal() + direction, choices.length)]);
        bumpCog(direction * 15f);
    }

    @Override
    protected void setEditable(boolean editable) {
        super.setEditable(editable);
        box.active = editable;
        box.animateGradientFromState();
    }

    @Override
    public void tick() {
        super.tick();
        box.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int index, int y, int x, int width, int height, int mouseX, int mouseY,
                       boolean hovered, float partialTicks) {
        super.render(graphics, index, y, x, width, height, mouseX, mouseY, hovered, partialTicks);

        int labelWidth = getLabelWidth(width);
        int left = x + labelWidth + GAP_BEFORE;
        int boxWidth = width - labelWidth - GAP_BEFORE - SPACE_AFTER;
        box.setX(left);
        box.setY(y + 10);
        box.setWidth(boxWidth);
        box.render(graphics, mouseX, mouseY, partialTicks);

        valueText.at(left + ARROW_SPACE, y + 10, 200)
                .withBounds(boxWidth - 2 * ARROW_SPACE, HEIGHT)
                .render(graphics);
    }

    @Override
    public void onValueChange(Enum<?> newValue) {
        super.onValueChange(newValue);
        valueText.withText(ConfigScreen.toHumanReadable(newValue.name().toLowerCase(Locale.ROOT)));
    }

    // Swaps Create's switch rows among these for one-box ones. Only this mod's own settings are swapped.
    static void replaceSwitches(List<ConfigScreenList.Entry> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (!(rows.get(i) instanceof EnumEntry theirs)) continue;
            ForgeConfigSpec.ConfigValue<Enum<?>> setting = settingFor(ClientConfig.SPEC.getValues(), theirs.getValue().getDeclaringClass());
            if (setting == null) continue;
            List<String> path = setting.getPath();
            ForgeConfigSpec.ValueSpec spec = ClientConfig.SPEC.getRaw(path);
            rows.set(i, new CreateSwitchEntry(ConfigScreen.toHumanReadable(path.get(path.size() - 1)), setting, spec));
        }
    }

    // this mod's setting that chooses among these (each of its switch settings has its own kind of choice), or null
    @SuppressWarnings("unchecked")
    private static ForgeConfigSpec.ConfigValue<Enum<?>> settingFor(UnmodifiableConfig settings, Class<?> choices) {
        for (Object entry : settings.valueMap().values()) {
            if (entry instanceof UnmodifiableConfig group) {
                ForgeConfigSpec.ConfigValue<Enum<?>> found = settingFor(group, choices);
                if (found != null) return found;
            } else if (entry instanceof ForgeConfigSpec.ConfigValue<?> value
                    && value.getDefault() instanceof Enum<?> choice && choice.getDeclaringClass() == choices) {
                return (ForgeConfigSpec.ConfigValue<Enum<?>>) value;
            }
        }
        return null;
    }
}
