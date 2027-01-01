package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

// The menu of a train assembler: the player's own things, and whether the assembler can build now. Which
// car is looked at is the screen's business alone (see TrainAssemblerScreen). Pressing Assemble sends
// the game's own message for a button in a menu, with a number that says which car in which colour.
public class TrainAssemblerMenu extends AbstractContainerMenu {
    // where the places are on the panel (its picture is made to fit: model_tools/TrainAssemblerBuilder.java)
    public static final int INVENTORY_X = 47, INVENTORY_Y = 144, HOTBAR_Y = 202;

    private static final int HOTBAR_START = 27, END = HOTBAR_START + 9;
    private static final int COLORS = DyeColor.values().length;

    // (null on clients, which are told its state)
    private final TrainAssemblerBlockEntity assembler;
    private final DataSlot state;

    // a client's
    public TrainAssemblerMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, (TrainAssemblerBlockEntity) null);
    }

    // the server's
    public TrainAssemblerMenu(int id, Inventory inventory, TrainAssemblerBlockEntity assembler) {
        super(AshenRail.TRAIN_ASSEMBLER_MENU.get(), id);
        this.assembler = assembler;

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_Y));
        }

        this.state = this.addDataSlot(assembler == null ? DataSlot.standalone() : new DataSlot() {
            @Override
            public int get() {
                return assembler.isRemoved() ? TrainAssemblerBlockEntity.TRACK_MISSING : assembler.getState();
            }

            @Override
            public void set(int value) {

            }
        });
    }

    // whether the assembler can build, or why not: one of the numbers in TrainAssemblerBlockEntity
    public int getState() {
        return this.state.get();
    }

    // the number of a car in a colour. (It is sent as one byte, which has room for sixteen cars.)
    public static int buttonFor(TrainBlueprint blueprint, DyeColor color) {
        return blueprint.ordinal() * COLORS + color.getId();
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        int number = button & 0xFF;
        TrainBlueprint[] blueprints = TrainBlueprint.values();
        if (this.assembler == null || number / COLORS >= blueprints.length) return false;

        this.assembler.assemble(player, blueprints[number / COLORS], DyeColor.byId(number % COLORS));
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.assembler != null && !this.assembler.isRemoved()
                && player.distanceToSqr(this.assembler.getBlockPos().getCenter()) <= 64.0d;
    }

    // a click with shift held: between the hotbar and the rest of the player's things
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
