package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

// What is in the steam locomotive's train menu: the place for its fuel, and the player's own
// things to take it from. (How it looks, with the switches, the boiler's water and the fire, is in
// SteamLocomotiveScreen, which reads those from the locomotive itself.)
public class SteamLocomotiveMenu extends AbstractContainerMenu {
    // where the places are on the panel (its picture is made to fit: model_tools/SteamMenuTexture.java)
    public static final int FUEL_X = 18, FUEL_Y = 94;
    private static final int INVENTORY_X = 8, INVENTORY_Y = 158, HOTBAR_Y = 216;

    private static final int FUEL_SLOT = 0;
    private static final int INVENTORY_START = 1;
    private static final int HOTBAR_START = INVENTORY_START + 27;
    private static final int END = HOTBAR_START + 9;

    // (null on a client that has lost sight of the locomotive in the meantime)
    private final SteamLocomotive locomotive;
    final ScheduleState schedule;

    // the server's
    public SteamLocomotiveMenu(int id, Inventory inventory, SteamLocomotive locomotive) {
        this(id, inventory, locomotive, locomotive.getFuel());
    }

    // a client's: it is told which locomotive, and then what is in each place
    public SteamLocomotiveMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, inventory.player.level().getEntity(buffer.readVarInt()) instanceof SteamLocomotive locomotive ? locomotive : null,
                new SimpleContainer(1));
    }

    private SteamLocomotiveMenu(int id, Inventory inventory, SteamLocomotive locomotive, Container fuel) {
        super(AshenRail.STEAM_LOCOMOTIVE_MENU.get(), id);
        this.locomotive = locomotive;
        this.schedule = new ScheduleState(locomotive);
        this.addDataSlot(this.schedule);

        this.addSlot(new Slot(fuel, 0, FUEL_X, FUEL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SteamLocomotive.burnTime(stack) > 0;
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_Y));
        }
    }

    public SteamLocomotive getLocomotive() {
        return this.locomotive;
    }

    // whether there is anything in the fuel's place
    public boolean hasFuelInPlace() {
        return this.slots.get(FUEL_SLOT).hasItem();
    }

    // it is the menu of someone riding the locomotive, and shuts when they get off
    @Override
    public boolean stillValid(Player player) {
        return this.locomotive != null && this.locomotive.isAlive() && player.getVehicle() == this.locomotive;
    }

    // a click on the boiler (see TankGauge.click)
    @Override
    public boolean clickMenuButton(Player player, int button) {
        this.setCarried(this.locomotive.pour(player, this.getCarried()));
        return true;
    }

    // A click with shift held: fuel goes to its place and back, anything else between the
    // player's hotbar and the rest of their things.
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        boolean moved;
        if (index == FUEL_SLOT) {
            moved = this.moveItemStackTo(stack, INVENTORY_START, END, true);
        } else {
            moved = SteamLocomotive.burnTime(stack) > 0 && this.moveItemStackTo(stack, FUEL_SLOT, FUEL_SLOT + 1, false);
            if (!moved) {
                moved = index < HOTBAR_START
                        ? this.moveItemStackTo(stack, HOTBAR_START, END, false)
                        : this.moveItemStackTo(stack, INVENTORY_START, HOTBAR_START, false);
            }
        }
        if (!moved) return ItemStack.EMPTY;

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;

        slot.onTake(player, stack);
        return before;
    }
}
