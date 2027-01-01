package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// The steam locomotive's train menu: a panel like a furnace's. At the top left is the light that says
// whether it is using fuel, the same as on the driver's display (see LeverHud: the locomotive has no
// power switch), and the switch for the lights of the train's other cars, if any of them has some. At
// the top right
// is the boiler, with as much water in it as there is, and lines to measure it by: one for every
// bucket, and a short one between. Under it is the fire, and to the left of that the place for the
// fuel. The flame is gray while the fire is out; lit, it burns down as a furnace's does, over the
// time that one piece of fuel lasts.
//
// The picture of the panel is made by model_tools/SteamMenuTexture.java. The water is the game's
// own water.
public class SteamLocomotiveScreen extends AbstractContainerScreen<SteamLocomotiveMenu> {
    private static final ResourceLocation PANEL = new ResourceLocation(AshenRail.MODID, "textures/gui/steam_locomotive.png");
    private static final ResourceLocation WATER = new ResourceLocation("block/water_still");
    // the colour that the game gives its gray picture of water in most places
    private static final float WATER_RED = 0x3F / 255.0f, WATER_GREEN = 0x76 / 255.0f, WATER_BLUE = 0xE4 / 255.0f;

    // where things are on the panel, and on the picture outside of it
    private static final int TANK_X = 112, TANK_Y = 7, TANK_WIDTH = 56, TANK_HEIGHT = 70;
    private static final int TANK_U = 176, TANK_V = 0;
    // (the water stands this far inside the tank; it is 60 pixels high, half a pixel for a unit)
    private static final int GLASS = 4, WATER_HEIGHT = 60, WATER_BOTTOM = TANK_Y + TANK_HEIGHT - 5;
    private static final int FLAME_X = 120, FLAME_Y = 82, FLAME_SIZE = 40;
    private static final int FLAME_U = 176, FLAME_V = 80;
    private static final int HINT_U = 176, HINT_V = 128;

    private static final Component USING_FUEL = Component.translatable("hud.ashenrail.using_fuel");
    private static final Component NO_POWER = Component.translatable("hud.ashenrail.no_power");
    private static final Component CHUTE_CLOSED = Component.translatable("gui.ashenrail.train_menu.chute_closed");

    private static final int WRITING = 0x404040;   // as on the game's own panels
    private static final int WARNING = 0xB02020;

    // the light for using fuel, with its rim, in the colours of the one on the driver's display
    private static final int LIGHT_X = 9, LIGHT_Y = 24, LIGHT = 7;
    private static final int LIGHT_RIM = 0xFF000000, LIGHT_DARK = 0xFF1F4D22, LIGHT_LIT = 0xFF4FC456;

    private MenuSwitch lights;

    public SteamLocomotiveScreen(SteamLocomotiveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        SteamLocomotive locomotive = this.menu.getLocomotive();
        if (locomotive == null) return;

        // (there are no lights in this locomotive: this switch is for the other cars)
        this.lights = new MenuSwitch.Lights(locomotive, Component.translatable("gui.ashenrail.train_menu.lights"), true);
        this.addRenderableWidget(this.lights.makeButton(this.leftPos + 8, this.topPos + 38, 96));
        this.showLights();
    }

    private void showLights() {
        this.lights.button.visible = this.menu.getLocomotive().getTrainLights() != TrainCar.TRAIN_LIGHTS_NONE;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.lights != null) this.lights.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        if (this.lights != null) {
            this.lights.refresh();
            this.showLights();
        }
        super.render(graphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        int left = this.leftPos, top = this.topPos;
        graphics.blit(PANEL, left, top, 0, 0, this.imageWidth, this.imageHeight);

        SteamLocomotive locomotive = this.menu.getLocomotive();
        int water = locomotive == null ? 0 : locomotive.getWater();
        int high = Mth.ceil(water * WATER_HEIGHT / (float) SteamLocomotive.MAX_WATER);
        if (high > 0) this.drawWater(graphics, left + TANK_X + GLASS, top + WATER_BOTTOM - high, TANK_WIDTH - 2 * GLASS, high);
        // the tank's rim and its lines, over the water
        graphics.blit(PANEL, left + TANK_X, top + TANK_Y, TANK_U, TANK_V, TANK_WIDTH, TANK_HEIGHT);

        // the light for using fuel. (With no fuel or no water there is red writing instead.)
        if (locomotive != null && locomotive.isSupplied()) {
            int x = left + LIGHT_X, y = top + LIGHT_Y;
            graphics.fill(x, y, x + LIGHT, y + LIGHT, LIGHT_RIM);
            graphics.fill(x + 1, y + 1, x + LIGHT - 1, y + LIGHT - 1, locomotive.isUsingFuel() ? LIGHT_LIT : LIGHT_DARK);
        }

        // the flame, as much of it as there is time left in what is burning
        if (locomotive != null && locomotive.isFireLit()) {
            int tall = Mth.clamp(Mth.ceil(locomotive.getFireLeft() * FLAME_SIZE / (float) Math.max(1, locomotive.getFireTotal())), 1, FLAME_SIZE);
            int down = FLAME_SIZE - tall;
            graphics.blit(PANEL, left + FLAME_X, top + FLAME_Y + down, FLAME_U, FLAME_V + down, FLAME_SIZE, tall);
        }

        // a faint piece of coal where the fuel goes, while there is none
        if (!this.menu.hasFuelInPlace()) {
            graphics.blit(PANEL, left + SteamLocomotiveMenu.FUEL_X, top + SteamLocomotiveMenu.FUEL_Y, HINT_U, HINT_V, 16, 16);
        }
    }

    // the game's picture of water, laid side by side from the bottom left corner up, and cut off
    // at the edges
    private void drawWater(GuiGraphics graphics, int x, int y, int width, int height) {
        TextureAtlasSprite sprite = this.minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(WATER);
        graphics.enableScissor(x, y, x + width, y + height);
        for (int up = 16; up < height + 16; up += 16) {
            for (int along = 0; along < width; along += 16) {
                graphics.blit(x + along, y + height - up, 0, 16, 16, sprite, WATER_RED, WATER_GREEN, WATER_BLUE, 1.0f);
            }
        }
        graphics.disableScissor();
        // the surface, a little lighter
        graphics.fill(x, y, x + width, y + 1, 0x60FFFFFF);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);

        SteamLocomotive locomotive = this.menu.getLocomotive();
        if (locomotive == null) return;

        if (locomotive.isSupplied()) graphics.drawString(this.font, USING_FUEL, LIGHT_X + LIGHT + 3, LIGHT_Y, WRITING, false);
        else graphics.drawString(this.font, NO_POWER, LIGHT_X, LIGHT_Y, WARNING, false);

        // how much there is in the tender behind, if there is one, and whether it is shut in
        Tender tender = locomotive.getTenderBehind();
        if (tender != null) {
            if (!tender.isChuteOpen()) graphics.drawString(this.font, CHUTE_CLOSED, 8, 66, WARNING, false);
            graphics.drawString(this.font, Component.translatable("gui.ashenrail.train_menu.tender", tender.getCoal(), Tender.MAX_COAL),
                    8, 76, WRITING, false);
        }
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        SteamLocomotive locomotive = this.menu.getLocomotive();
        if (locomotive == null || !this.menu.getCarried().isEmpty()) return;

        if (this.isHovering(LIGHT_X, LIGHT_Y, 90, LIGHT, mouseX, mouseY)) {
            Component says = locomotive.isSupplied() ? Component.translatable("gui.ashenrail.train_menu.using_fuel.tooltip") : locomotive.getNoPowerMessage();
            graphics.renderTooltip(this.font, this.font.split(says, 170), mouseX, mouseY);
        } else if (this.isHovering(TANK_X, TANK_Y, TANK_WIDTH, TANK_HEIGHT, mouseX, mouseY)) {
            String buckets = String.format(Locale.ROOT, "%.1f", locomotive.getWater() / (double) SteamLocomotive.UNITS_IN_BUCKET);
            graphics.renderComponentTooltip(this.font, List.of(
                    Component.translatable("gui.ashenrail.train_menu.water", locomotive.getWater(), SteamLocomotive.MAX_WATER),
                    Component.translatable("gui.ashenrail.train_menu.water.buckets", buckets, SteamLocomotive.MAX_WATER / SteamLocomotive.UNITS_IN_BUCKET)
                            .withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (this.isHovering(FLAME_X, FLAME_Y, FLAME_SIZE, FLAME_SIZE, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            if (locomotive.isFireLit()) {
                lines.add(Component.translatable("gui.ashenrail.train_menu.fire", locomotive.getFireLeft()));
                if (!locomotive.isUsingFuel()) {
                    lines.add(Component.translatable("gui.ashenrail.train_menu.fire.resting").withStyle(ChatFormatting.GRAY));
                }
            } else {
                lines.add(Component.translatable("gui.ashenrail.train_menu.fire.out"));
            }
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        }
    }

    // the key that opened the menu closes it again
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (ClientModEvents.MENU_KEY.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
