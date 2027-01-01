package com.ashenlight.ashenrail;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

// The menu of a train assembler. At the top left is the name of a car between two arrows, which go
// through all the cars there are, and under it what that car is made of. At the top right the car
// itself turns round in a black box, where the mouse can take hold of it and turn it; under that are
// two more arrows for its colour, and the button that builds it. The player's things are below.
//
// The picture of the panel is made by model_tools/TrainAssemblerBuilder.java.
public class TrainAssemblerScreen extends AbstractContainerScreen<TrainAssemblerMenu> {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/train_assembler.png");

    // Where things are on the panel. The arrows stay where they are however long the name between
    // them is: a name that is too long for the space is written smaller.
    private static final int ARROW_WIDTH = 12, ARROW_HEIGHT = 14;
    private static final int NAME_X = 8, NAME_Y = 18, NAME_WIDTH = 130;
    private static final int LIST_X = 8, LIST_Y = 35, LIST_WIDTH = 130, ROW = 18;
    private static final int VIEW_X = 144, VIEW_Y = 18, VIEW_WIDTH = 104, VIEW_HEIGHT = 74;
    private static final int COLOR_Y = 95;
    private static final int BUTTON_Y = 112, BUTTON_HEIGHT = 18;
    private static final int STATE_Y = 133;

    private static final int WRITING = 0x404040;   // as on the game's own panels
    private static final int WARNING = 0xB02020;

    // how the car turns when it is left alone, in degrees per second, and how far it turns for each
    // pixel that the mouse pulls it
    private static final float TURNS = 30.0f, PULLS = 1.5f;
    private static final float CAR_SIZE = 84.0f;   // the length of its longest side, in pixels

    private static final Component ASSEMBLE = Component.translatable("gui.ashenrail.assembler.assemble");
    private static final Component NOT_ENOUGH = Component.translatable("gui.ashenrail.assembler.not_enough");
    private static final Component CREATIVE = Component.translatable("gui.ashenrail.assembler.creative").withStyle(ChatFormatting.GRAY);

    // what was looked at last is there again when the menu is opened the next time
    private static TrainBlueprint blueprint = TrainBlueprint.STEAM_LOCOMOTIVE;
    private static DyeColor color = DyeColor.RED;

    private Button assemble;
    private Component shownReason = null;

    private float yaw = 35.0f, pitch = 20.0f;
    private boolean held = false;
    private long turnedAt = Util.getMillis();

    public TrainAssemblerScreen(TrainAssemblerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 256;
        this.imageHeight = 226;
        this.inventoryLabelX = TrainAssemblerMenu.INVENTORY_X;
        this.inventoryLabelY = STATE_Y;
    }

    @Override
    protected void init() {
        super.init();
        this.addArrows(NAME_X, NAME_Y, NAME_WIDTH, by -> blueprint = next(TrainBlueprint.values(), blueprint, by));
        this.addArrows(VIEW_X, COLOR_Y, VIEW_WIDTH, by -> color = next(DyeColor.values(), color, by));

        this.assemble = this.addRenderableWidget(Button.builder(ASSEMBLE, pressed ->
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, TrainAssemblerMenu.buttonFor(blueprint, color)))
                .bounds(this.leftPos + VIEW_X, this.topPos + BUTTON_Y, VIEW_WIDTH, BUTTON_HEIGHT).build());
        this.refreshButton();
    }

    private interface Step {
        void by(int step);
    }

    // one arrow at each end of a space this wide
    private void addArrows(int x, int y, int width, Step step) {
        this.addRenderableWidget(Button.builder(Component.literal("<"), pressed -> step.by(-1))
                .bounds(this.leftPos + x, this.topPos + y, ARROW_WIDTH, ARROW_HEIGHT).build());
        this.addRenderableWidget(Button.builder(Component.literal(">"), pressed -> step.by(1))
                .bounds(this.leftPos + x + width - ARROW_WIDTH, this.topPos + y, ARROW_WIDTH, ARROW_HEIGHT).build());
    }

    // (after the last comes the first again)
    private static <T extends Enum<T>> T next(T[] all, T now, int step) {
        return all[Math.floorMod(now.ordinal() + step, all.length)];
    }

    // ---- whether it can be built ------------------------------------------------------------------

    private boolean isFree() {
        return this.minecraft.player.getAbilities().instabuild;
    }

    // what is wrong with the track, or null
    private Component trackProblem() {
        String problem = switch (this.menu.getState()) {
            case TrainAssemblerBlockEntity.READY -> null;
            case TrainAssemblerBlockEntity.TRACK_OCCUPIED -> "track_occupied";
            case TrainAssemblerBlockEntity.NO_ROOM -> "no_room";
            default -> "track_missing";
        };
        return problem == null ? null : Component.translatable("gui.ashenrail.assembler." + problem);
    }

    private void refreshButton() {
        Component reason = this.trackProblem();
        if (reason == null && !this.isFree() && !blueprint.isAffordable(this.minecraft.player.getInventory())) reason = NOT_ENOUGH;

        this.assemble.active = reason == null;
        if (reason == null ? this.shownReason != null : !reason.equals(this.shownReason)) {
            this.assemble.setTooltip(reason == null ? null : Tooltip.create(reason));
            this.shownReason = reason;
        }
    }

    // ---- drawing ------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        this.refreshButton();
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.blit(PANEL, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);

        // what it is made of
        for (int i = 0; i < blueprint.materials.size(); i++) {
            TrainBlueprint.Material material = blueprint.materials.get(i);
            int x = this.leftPos + LIST_X + 3, y = this.topPos + LIST_Y + 3 + i * ROW;
            graphics.renderItem(new ItemStack(material.item()), x, y);
            this.writeFitted(graphics, Component.translatable("gui.ashenrail.assembler.need", material.count(), material.item().getDescription()),
                    x + 20, y + 4, LIST_WIDTH - 26, false);
        }

        this.turnCar();
        int x = this.leftPos + VIEW_X, y = this.topPos + VIEW_Y;
        graphics.enableScissor(x + 1, y + 1, x + VIEW_WIDTH - 1, y + VIEW_HEIGHT - 1);
        TrainCarItemRenderer.drawInMenu(graphics, blueprint.coloredId(color), x + VIEW_WIDTH / 2, y + VIEW_HEIGHT / 2, CAR_SIZE, this.yaw, this.pitch);
        graphics.disableScissor();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        int room = 2 * (ARROW_WIDTH + 2);
        this.writeFitted(graphics, blueprint.getName(), NAME_X + NAME_WIDTH / 2, NAME_Y + 3, NAME_WIDTH - room, true);
        this.writeFitted(graphics, Component.translatable("color.minecraft." + color.getName()), VIEW_X + VIEW_WIDTH / 2, COLOR_Y + 3, VIEW_WIDTH - room, true);

        Component problem = this.trackProblem();
        if (problem != null) graphics.drawString(this.font, problem, VIEW_X + VIEW_WIDTH - this.font.width(problem), STATE_Y, WARNING, false);
    }

    // writes something no wider than `room`, from x on or with its middle there
    private void writeFitted(GuiGraphics graphics, Component text, int x, int y, int room, boolean centred) {
        int width = this.font.width(text);
        float scale = Math.min(1.0f, room / (float) width);

        graphics.pose().pushPose();
        graphics.pose().translate(x, y + this.font.lineHeight * (1.0f - scale) / 2.0f, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
        graphics.drawString(this.font, text, centred ? -width / 2 : 0, 0, WRITING, false);
        graphics.pose().popPose();
    }

    // how much of a material there is and how much it takes, in red while that is not enough
    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) return;

        for (int i = 0; i < blueprint.materials.size(); i++) {
            if (!this.isHovering(LIST_X + 1, LIST_Y + 2 + i * ROW, LIST_WIDTH - 2, ROW - 1, mouseX, mouseY)) continue;

            TrainBlueprint.Material material = blueprint.materials.get(i);
            int have = TrainBlueprint.count(this.minecraft.player.getInventory(), material.item());
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.ashenrail.assembler.have", have, material.count(), material.item().getDescription())
                    .withStyle(have >= material.count() ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (this.isFree()) lines.add(CREATIVE);
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        }
    }

    // ---- the car in the box -------------------------------------------------------------------------

    private void turnCar() {
        long now = Util.getMillis();
        if (!this.held) this.yaw = Mth.wrapDegrees(this.yaw + (now - this.turnedAt) / 1000.0f * TURNS);
        this.turnedAt = now;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.isHovering(VIEW_X, VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT, mouseX, mouseY)) {
            this.held = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double movedX, double movedY) {
        if (this.held) {
            this.yaw = Mth.wrapDegrees(this.yaw - (float) movedX * PULLS);
            this.pitch = Mth.clamp(this.pitch + (float) movedY * PULLS, -90.0f, 90.0f);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, movedX, movedY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.held && button == 0) {
            this.held = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
