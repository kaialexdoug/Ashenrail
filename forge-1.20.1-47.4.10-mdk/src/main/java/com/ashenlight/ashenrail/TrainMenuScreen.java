package com.ashenlight.ashenrail;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

// The train menu, opened with its key (G) by someone riding a train. There is nothing in it
// yet: it says so, and has a button to close it. It looks like the game's own menus, and the
// game goes on behind it.
public class TrainMenuScreen extends Screen {
    private static final Component NOTHING_YET = Component.translatable("gui.ashenrail.train_menu.empty");

    public TrainMenuScreen() {
        super(Component.translatable("gui.ashenrail.train_menu"));
    }

    @Override
    protected void init() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                .bounds(this.width / 2 - 100, this.height / 2 + 24, 200, 20)
                .build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 40, 0xFFFFFF);
        graphics.drawCenteredString(this.font, NOTHING_YET, this.width / 2, this.height / 2 - 12, 0xA0A0A0);
        super.render(graphics, mouseX, mouseY, partialTicks);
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

    // the train does not stop while its menu is open
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
