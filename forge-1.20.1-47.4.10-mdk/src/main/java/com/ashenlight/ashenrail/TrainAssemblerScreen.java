package com.ashenlight.ashenrail;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

// The menu of a train assembler. On the left is the train that stands on its plates: its name, and a list
// of its cars from the front to the rear, each with buttons to move it forward or back and to take it out.
// On the right is the car to add: its name between two arrows, which go through all the cars there are;
// the car itself, which turns round in a black box, where the mouse can take hold of it; two more arrows
// for its variant, which is its colour or its wood - with two for its form beside them, if it has more than
// one; what it is made of; and the button that adds it. The player's things are below that.
//
// The picture of the panel is made by model_tools/TrainAssemblerBuilder.java, where the same numbers are.
public class TrainAssemblerScreen extends AbstractContainerScreen<TrainAssemblerMenu> {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/train_assembler.png");
    private static final int PICTURE_WIDTH = 512, PICTURE_HEIGHT = 256;

    // the train
    private static final int NAME_X = 7, NAME_Y = 7, NAME_WIDTH = 166, NAME_HEIGHT = 14;
    private static final int TITLE_Y = 26;
    private static final int LIST_X = 8, LIST_Y = 38, LIST_WIDTH = 164, ROWS = 12, ROW = 16;
    private static final int BAR_WIDTH = 6, ROW_WIDTH = LIST_WIDTH - BAR_WIDTH - 1;
    // the three buttons at the right end of a row, and where their pictures are: a column for each button,
    // and in it, one under the other, how it looks by itself, under the pointer, and when it is no use
    private static final int ICON_WIDTH = 11, ICON_HEIGHT = 12, ICONS_X = ROW_WIDTH - 3 * ICON_WIDTH - 2;
    private static final int ICON_U = 352, ICON_V = 0;
    private static final int FORWARD = 0, BACK = 1, REMOVE = 2;

    // the car to add
    private static final int ARROW_WIDTH = 12, ARROW_HEIGHT = 14;
    private static final int CAR_X = 178, CAR_WIDTH = 162;
    private static final int CAR_Y = 7, VARIANT_Y = 84;
    // (where the form is chosen beside the colour, each has half of the row)
    private static final int HALF_WIDTH = 80;
    private static final int VIEW_Y = 23, VIEW_HEIGHT = 59;
    private static final int NEEDS_Y = 101, NEEDS_ROWS = 3, NEEDS_ROW = 11, NEEDS_COLUMNS = 2;
    private static final int ADD_Y = 137, ADD_HEIGHT = 16;

    private static final int WRITING = 0x404040;   // as on the game's own panels
    private static final int WARNING = 0xB02020;
    private static final int ON_DARK = 0xFFFFFF, FAINT = 0xA0A0A0;

    // how the car turns when it is left alone, in degrees per second, and how far it turns for each
    // pixel that the mouse pulls it
    private static final float TURNS = 30.0f, PULLS = 1.5f;
    private static final float CAR_SIZE = 74.0f;   // the length of its longest side, in pixels

    private static final Component TRAIN_NAME = Component.translatable("gui.ashenrail.assembler.train_name");
    private static final Component LIST_TITLE = Component.translatable("gui.ashenrail.assembler.list");
    private static final Component EMPTY = Component.translatable("gui.ashenrail.assembler.empty");
    private static final Component ADD = Component.translatable("gui.ashenrail.assembler.add");
    private static final Component NOT_ENOUGH = Component.translatable("gui.ashenrail.assembler.not_enough");
    private static final Component[] ICON_TIPS = {Component.translatable("gui.ashenrail.assembler.forward"),
            Component.translatable("gui.ashenrail.assembler.back"), Component.translatable("gui.ashenrail.assembler.remove")};

    // what was looked at last is there again when the menu is opened the next time
    private static TrainBlueprint blueprint = TrainBlueprint.STEAM_LOCOMOTIVE;
    // (the colour for the next car that comes in colours, and the wood for the next wooden one)
    private static int color = DyeColor.RED.getId(), wood = 0;
    private static int form = 0;

    private EditBox name;
    // the train's name as the server last told it
    private String toldName = "";
    private Button[] formArrows, lookArrows;
    private Button add;
    private Component shownReason = null;

    // how many rows the two lists are rolled down, and whether the mouse has hold of the bar of the first
    private int rolled = 0, needsRolled = 0;
    private boolean barHeld = false;

    private float yaw = 35.0f, pitch = 20.0f;
    private boolean held = false;
    private long turnedAt = Util.getMillis();

    public TrainAssemblerScreen(TrainAssemblerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 347;
        this.imageHeight = 238;
    }

    static void receive(AssemblerLook.Message message) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.containerMenu instanceof TrainAssemblerMenu menu && menu.containerId == message.menu()) menu.setLook(message.look());
    }

    @Override
    protected void init() {
        super.init();

        // (when the window changes its size, what was written stays)
        String written = this.name == null ? this.menu.getLook().name() : this.name.getValue();
        this.name = new EditBox(this.font, this.leftPos + NAME_X + 4, this.topPos + NAME_Y + 3, NAME_WIDTH - 8, NAME_HEIGHT - 4, TRAIN_NAME);
        this.name.setBordered(false);
        this.name.setMaxLength(TrainCar.NAME_LENGTH);
        this.name.setHint(TRAIN_NAME.copy().withStyle(ChatFormatting.GRAY));
        this.name.setValue(written);
        this.name.setResponder(now -> NetworkPacket.CHANNEL.sendToServer(AssemblerRequest.name(this.menu.containerId, now)));
        this.toldName = this.menu.getLook().name();
        this.addRenderableWidget(this.name);

        this.addArrows(CAR_Y, by -> {
            blueprint = next(TrainBlueprint.values(), blueprint, by);
            this.needsRolled = 0;
            this.placeArrows();
        });
        this.formArrows = this.addArrows(VARIANT_Y, by -> form = Math.floorMod(form() + by, blueprint.forms()));
        this.lookArrows = this.addArrows(VARIANT_Y, by -> {
            if (blueprint.isWooden()) wood = Math.floorMod(wood + by, blueprint.looks());
            else color = Math.floorMod(color + by, blueprint.looks());
        });
        this.placeArrows();

        this.add = this.addRenderableWidget(Button.builder(ADD, pressed ->
                        NetworkPacket.CHANNEL.sendToServer(AssemblerRequest.add(this.menu.containerId, blueprint, variant())))
                .bounds(this.leftPos + CAR_X, this.topPos + ADD_Y, CAR_WIDTH, ADD_HEIGHT).build());
        this.refreshButton();
    }

    // the variant that is chosen for the car that is shown (see TrainCar.getVariant)
    private static int variant() {
        return blueprint.variant(form(), blueprint.isWooden() ? wood : color);
    }

    private static int form() {
        return Math.min(form, blueprint.forms() - 1);
    }

    private static boolean hasForms() {
        return blueprint.forms() > 1;
    }

    // where the colour's part of its row begins, and how wide it is
    private static int lookX() {
        return hasForms() ? CAR_X + CAR_WIDTH - HALF_WIDTH : CAR_X;
    }

    private static int lookWidth() {
        return hasForms() ? HALF_WIDTH : CAR_WIDTH;
    }

    private interface Step {
        void by(int step);
    }

    // one arrow at each end of the space for the car
    private Button[] addArrows(int y, Step step) {
        return new Button[]{
                this.addRenderableWidget(Button.builder(Component.literal("<"), pressed -> step.by(-1))
                        .bounds(this.leftPos + CAR_X, this.topPos + y, ARROW_WIDTH, ARROW_HEIGHT).build()),
                this.addRenderableWidget(Button.builder(Component.literal(">"), pressed -> step.by(1))
                        .bounds(this.leftPos + CAR_X + CAR_WIDTH - ARROW_WIDTH, this.topPos + y, ARROW_WIDTH, ARROW_HEIGHT).build())};
    }

    private void placeArrows() {
        for (Button arrow : this.formArrows) arrow.visible = hasForms();
        this.formArrows[1].setX(this.leftPos + CAR_X + HALF_WIDTH - ARROW_WIDTH);
        this.lookArrows[0].setX(this.leftPos + lookX());
    }

    // (after the last comes the first again)
    private static <T extends Enum<T>> T next(T[] all, T now, int step) {
        return all[Math.floorMod(now.ordinal() + step, all.length)];
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.name.tick();

        // the train has another name than before: someone else named it, or it is another train
        String told = this.menu.getLook().name();
        if (!told.equals(this.toldName)) {
            this.toldName = told;
            if (!this.name.isFocused() && !told.equals(this.name.getValue())) this.name.setValue(told);
        }
    }

    // ---- whether it can be built ------------------------------------------------------------------

    private boolean isFree() {
        return this.minecraft.player.getAbilities().instabuild;
    }

    // why no car can be added now, or null
    private Component problem() {
        AssemblerLook look = this.menu.getLook();
        String problem = switch (look.state()) {
            case TrainAssemblerBlockEntity.READY -> look.cars().size() >= look.most() ? "full" : look.fits(blueprint) ? null : "no_room";
            case TrainAssemblerBlockEntity.TRACK_OCCUPIED -> "track_occupied";
            case TrainAssemblerBlockEntity.NO_ROOM -> "no_room";
            case TrainAssemblerBlockEntity.MOVING -> "moving";
            case TrainAssemblerBlockEntity.NOT_IN_PLACE -> "not_in_place";
            default -> "track_missing";
        };
        return problem == null ? null : Component.translatable("gui.ashenrail.assembler." + problem);
    }

    // What is wrong with the track or the train is written on the button itself. That there are not
    // enough materials can be seen above it, and is said beside the pointer.
    private void refreshButton() {
        Component problem = this.problem();
        this.add.setMessage(problem == null ? ADD : problem);

        Component reason = problem == null && !this.isFree() && !blueprint.isAffordable(this.minecraft.player.getInventory(), variant()) ? NOT_ENOUGH : null;
        this.add.active = problem == null && reason == null;
        if (reason != this.shownReason) {
            this.add.setTooltip(reason == null ? null : Tooltip.create(reason));
            this.shownReason = reason;
        }
    }

    // ---- the list of cars -----------------------------------------------------------------------------

    private List<AssemblerLook.Car> cars() {
        return this.menu.getLook().cars();
    }

    private int mostRolled() {
        return Math.max(0, this.cars().size() - ROWS);
    }

    // whether one of the buttons of a row does anything now
    private boolean canPress(int row, int icon) {
        if (this.menu.getLook().state() != TrainAssemblerBlockEntity.READY) return false;
        return icon == REMOVE || (icon == FORWARD ? row > 0 : row < this.cars().size() - 1);
    }

    // the row whose button the pointer is over, times three, plus which button it is; or -1
    private int iconAt(double mouseX, double mouseY) {
        double x = mouseX - this.leftPos - LIST_X - ICONS_X, y = mouseY - this.topPos - LIST_Y;
        if (x < 0 || x >= 3 * ICON_WIDTH || y < 0 || y >= ROWS * ROW) return -1;
        int row = (int) y / ROW + this.rolled;
        double down = y % ROW - 2;
        return row < this.cars().size() && down >= 0 && down < ICON_HEIGHT ? row * 3 + (int) x / ICON_WIDTH : -1;
    }

    // what a car of the list was built by, or null
    private static TrainBlueprint blueprintOf(AssemblerLook.Car car) {
        return car.blueprint() >= 0 && car.blueprint() < TrainBlueprint.values().length ? TrainBlueprint.values()[car.blueprint()] : null;
    }

    private static Component nameOf(AssemblerLook.Car car, Entity entity) {
        TrainBlueprint made = blueprintOf(car);
        if (made != null) return made.getName(car.variant());
        return entity == null ? Component.literal("?") : entity.getType().getDescription();
    }

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        List<AssemblerLook.Car> cars = this.cars();
        this.rolled = Mth.clamp(this.rolled, 0, this.mostRolled());
        int left = this.leftPos + LIST_X, top = this.topPos + LIST_Y, pointed = this.iconAt(mouseX, mouseY);

        if (cars.isEmpty()) graphics.drawCenteredString(this.font, EMPTY, left + ROW_WIDTH / 2, top + ROWS * ROW / 2 - 4, FAINT);

        for (int i = 0; i < ROWS && i + this.rolled < cars.size(); i++) {
            int row = i + this.rolled, y = top + i * ROW;
            AssemblerLook.Car car = cars.get(row);

            // a plate, lighter at the top, with a strip of the car's colour, or its wood's, at its left end
            TrainBlueprint made = blueprintOf(car);
            graphics.fill(left, y, left + ROW_WIDTH, y + ROW - 1, 0xFF5B5B5B);
            graphics.fill(left, y, left + ROW_WIDTH, y + 1, 0xFF787878);
            graphics.fill(left + 1, y + 2, left + 5, y + ROW - 2, 0xFF1E1E1E);
            graphics.fill(left + 2, y + 3, left + 4, y + ROW - 3, 0xFF000000 | (made == null ? FAINT : made.variantColor(car.variant())));

            Component says = Component.translatable("gui.ashenrail.assembler.car", row + 1, nameOf(car, this.minecraft.level.getEntity(car.entity())));
            FittedText.draw(graphics, this.font, says, left + 8, y + 4, ICONS_X - 10, false, ON_DARK);

            for (int icon = 0; icon < 3; icon++) {
                int looks = !this.canPress(row, icon) ? 2 : pointed == row * 3 + icon ? 1 : 0;
                graphics.blit(PANEL, left + ICONS_X + icon * ICON_WIDTH, y + 2, ICON_U + icon * ICON_WIDTH, ICON_V + looks * ICON_HEIGHT,
                        ICON_WIDTH, ICON_HEIGHT, PICTURE_WIDTH, PICTURE_HEIGHT);
            }
        }

        // the bar, while there are more rows than there is room for
        if (this.mostRolled() > 0) {
            int tall = ROWS * ROW * ROWS / cars.size(), down = (ROWS * ROW - tall) * this.rolled / this.mostRolled();
            int x = left + LIST_WIDTH - BAR_WIDTH;
            graphics.fill(x, top + down, x + BAR_WIDTH, top + down + tall, 0xFF8B8B8B);
            graphics.fill(x, top + down, x + BAR_WIDTH - 1, top + down + tall - 1, 0xFFC6C6C6);
        }
    }

    private void pullBar(double mouseY) {
        int tall = ROWS * ROW * ROWS / Math.max(ROWS, this.cars().size()), room = ROWS * ROW - tall;
        double at = mouseY - this.topPos - LIST_Y - tall / 2.0d;
        this.rolled = room <= 0 ? 0 : Mth.clamp((int) Math.round(at * this.mostRolled() / room), 0, this.mostRolled());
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
        graphics.blit(PANEL, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, PICTURE_WIDTH, PICTURE_HEIGHT);
        this.drawList(graphics, mouseX, mouseY);

        // what the car is made of
        List<TrainBlueprint.Material> needs = blueprint.materials(variant());
        this.needsRolled = Mth.clamp(this.needsRolled, 0, mostNeedsRolled(needs));
        for (int i = 0; i < NEEDS_ROWS * NEEDS_COLUMNS && i + this.needsRolled * NEEDS_COLUMNS < needs.size(); i++) {
            TrainBlueprint.Material material = needs.get(i + this.needsRolled * NEEDS_COLUMNS);
            int x = this.leftPos + CAR_X + 2 + i % NEEDS_COLUMNS * (CAR_WIDTH / NEEDS_COLUMNS), y = this.topPos + NEEDS_Y + i / NEEDS_COLUMNS * NEEDS_ROW;

            // (a small picture of it)
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0.0f);
            graphics.pose().scale(0.6875f, 0.6875f, 1.0f);
            graphics.renderItem(new ItemStack(material.item()), 0, 0);
            graphics.pose().popPose();

            boolean enough = this.isFree() || TrainBlueprint.count(this.minecraft.player.getInventory(), material.item()) >= material.count();
            FittedText.draw(graphics, this.font, Component.translatable("gui.ashenrail.assembler.need", material.count(), material.item().getDescription()),
                    x + 13, y + 2, CAR_WIDTH / NEEDS_COLUMNS - 17, false, enough ? WRITING : WARNING);
        }

        this.turnCar();
        int x = this.leftPos + CAR_X, y = this.topPos + VIEW_Y;
        graphics.enableScissor(x + 1, y + 1, x + CAR_WIDTH - 1, y + VIEW_HEIGHT - 1);
        TrainCarItemRenderer.drawInMenu(graphics, blueprint.variantId(variant()), x + CAR_WIDTH / 2, y + VIEW_HEIGHT / 2, CAR_SIZE, this.yaw, this.pitch);
        graphics.disableScissor();
    }

    private static int mostNeedsRolled(List<TrainBlueprint.Material> needs) {
        return Math.max(0, (needs.size() + NEEDS_COLUMNS - 1) / NEEDS_COLUMNS - NEEDS_ROWS);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, LIST_TITLE, NAME_X + 1, TITLE_Y, WRITING, false);
        AssemblerLook look = this.menu.getLook();
        String count = look.cars().size() + "/" + look.most();
        graphics.drawString(this.font, count, NAME_X + NAME_WIDTH - this.font.width(count), TITLE_Y, look.cars().size() >= look.most() ? WARNING : WRITING, false);

        int room = CAR_WIDTH - 2 * (ARROW_WIDTH + 2), middle = CAR_X + CAR_WIDTH / 2;
        FittedText.draw(graphics, this.font, blueprint.getName(variant()), middle, CAR_Y + 3, room, true, WRITING);
        int taken = 2 * (ARROW_WIDTH + 2);
        if (hasForms()) FittedText.draw(graphics, this.font, blueprint.formName(form()), CAR_X + HALF_WIDTH / 2, VARIANT_Y + 3, HALF_WIDTH - taken, true, WRITING);
        FittedText.draw(graphics, this.font, blueprint.lookName(variant()), lookX() + lookWidth() / 2, VARIANT_Y + 3, lookWidth() - taken, true, WRITING);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) return;

        int icon = this.iconAt(mouseX, mouseY);
        if (icon >= 0 && this.canPress(icon / 3, icon % 3)) graphics.renderTooltip(this.font, ICON_TIPS[icon % 3], mouseX, mouseY);

        // how much of a material there is and how much it takes, in red while that is not enough
        List<TrainBlueprint.Material> needs = blueprint.materials(variant());
        for (int i = 0; i < NEEDS_ROWS * NEEDS_COLUMNS && i + this.needsRolled * NEEDS_COLUMNS < needs.size(); i++) {
            int wide = CAR_WIDTH / NEEDS_COLUMNS;
            if (!this.isHovering(CAR_X + 1 + i % NEEDS_COLUMNS * wide, NEEDS_Y + i / NEEDS_COLUMNS * NEEDS_ROW, wide - 2, NEEDS_ROW - 1, mouseX, mouseY)) continue;

            TrainBlueprint.Material material = needs.get(i + this.needsRolled * NEEDS_COLUMNS);
            int have = TrainBlueprint.count(this.minecraft.player.getInventory(), material.item());
            graphics.renderTooltip(this.font, Component.translatable("gui.ashenrail.assembler.have", have, material.count(), material.item().getDescription())
                    .withStyle(have >= material.count() ? ChatFormatting.GREEN : ChatFormatting.RED), mouseX, mouseY);
        }
    }

    private void turnCar() {
        long now = Util.getMillis();
        if (!this.held) this.yaw = Mth.wrapDegrees(this.yaw + (now - this.turnedAt) / 1000.0f * TURNS);
        this.turnedAt = now;
    }

    // ---- the mouse and the keys -------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // (a click anywhere else ends the writing of the name)
        if (!this.name.isMouseOver(mouseX, mouseY)) {
            this.name.setFocused(false);
            if (this.getFocused() == this.name) this.setFocused(null);
        }
        if (button == 0) {
            int icon = this.iconAt(mouseX, mouseY);
            if (icon >= 0) {
                if (this.canPress(icon / 3, icon % 3)) {
                    AssemblerRequest.What what = switch (icon % 3) {
                        case FORWARD -> AssemblerRequest.What.FORWARD;
                        case BACK -> AssemblerRequest.What.BACK;
                        default -> AssemblerRequest.What.REMOVE;
                    };
                    NetworkPacket.CHANNEL.sendToServer(AssemblerRequest.of(this.menu.containerId, what, this.cars().get(icon / 3).entity()));
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                }
                return true;
            }
            if (this.mostRolled() > 0 && this.isHovering(LIST_X + LIST_WIDTH - BAR_WIDTH, LIST_Y, BAR_WIDTH, ROWS * ROW, mouseX, mouseY)) {
                this.barHeld = true;
                this.pullBar(mouseY);
                return true;
            }
            if (this.isHovering(CAR_X, VIEW_Y, CAR_WIDTH, VIEW_HEIGHT, mouseX, mouseY)) {
                this.held = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double movedX, double movedY) {
        if (this.barHeld) {
            this.pullBar(mouseY);
            return true;
        }
        if (this.held) {
            this.yaw = Mth.wrapDegrees(this.yaw - (float) movedX * PULLS);
            this.pitch = Mth.clamp(this.pitch + (float) movedY * PULLS, -90.0f, 90.0f);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, movedX, movedY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if ((this.held || this.barHeld) && button == 0) {
            this.held = false;
            this.barHeld = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double by) {
        if (this.isHovering(LIST_X, LIST_Y, LIST_WIDTH, ROWS * ROW, mouseX, mouseY)) {
            this.rolled = Mth.clamp(this.rolled - (int) Math.signum(by), 0, this.mostRolled());
            return true;
        }
        if (this.isHovering(CAR_X, NEEDS_Y, CAR_WIDTH, NEEDS_ROWS * NEEDS_ROW, mouseX, mouseY)) {
            this.needsRolled = Mth.clamp(this.needsRolled - (int) Math.signum(by), 0, mostNeedsRolled(blueprint.materials(variant())));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, by);
    }

    // while the name is being written, the letters in it do nothing else
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.name.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                this.name.setFocused(false);
                this.setFocused(null);
                return true;
            }
            if (keyCode != GLFW.GLFW_KEY_ESCAPE) return this.name.keyPressed(keyCode, scanCode, modifiers) || this.name.canConsumeInput();
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
