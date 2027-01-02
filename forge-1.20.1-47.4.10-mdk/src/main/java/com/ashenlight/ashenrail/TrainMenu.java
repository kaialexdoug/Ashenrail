package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// What is in the train menu of every car but the steam locomotive (see SteamLocomotiveMenu): the
// player's own things. How it looks, with the switches and the diesel locomotive's tank, is in
// TrainMenuScreen, which reads those from the car itself.
public class TrainMenu extends AbstractContainerMenu {
    // where the places are on the panel (its picture is made to fit: model_tools/SteamMenuTexture.java)
    private static final int INVENTORY_X = 8, INVENTORY_Y = 124, HOTBAR_Y = 182;
    // In a locomotive they are this much further down: there are the slider for the speed limit and the
    // button for the schedule above them. (Its rows are closer together: the game's menus are to fit on a
    // screen of 240 pixels' height.)
    static final int LIMIT_ROW = 29;
    private static final int HOTBAR_START = 27, END = HOTBAR_START + 9;

    // (null on a client that has lost sight of the car in the meantime)
    private final TrainCar car;

    // the server's
    public TrainMenu(int id, Inventory inventory, TrainCar car) {
        super(AshenRail.TRAIN_MENU.get(), id);
        this.car = car;

        int lower = car != null && car.isLocomotive() ? LIMIT_ROW : 0;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + lower + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_Y + lower));
        }
    }

    // a client's: it is told which car
    public TrainMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, inventory.player.level().getEntity(buffer.readVarInt()) instanceof TrainCar car ? car : null);
    }

    public TrainCar getCar() {
        return this.car;
    }

    // it is the menu of someone riding the car, and shuts when they get off
    @Override
    public boolean stillValid(Player player) {
        return this.car != null && this.car.isAlive() && player.getVehicle() == this.car;
    }

    // a click on the tank (see TankGauge.click)
    @Override
    public boolean clickMenuButton(Player player, int button) {
        this.setCarried(this.car.pour(player, this.getCarried()));
        return true;
    }

    // a click with shift held: between the player's hotbar and the rest of their things
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved = index < HOTBAR_START
                ? this.moveItemStackTo(stack, HOTBAR_START, END, false)
                : this.moveItemStackTo(stack, 0, HOTBAR_START, false);
        if (!moved) return ItemStack.EMPTY;

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }
}
