package com.ashenlight.ashenrail;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

// The clicks that put something into a car, or take something out of it. (Server only.)
//
// The game clicks again and again while the button is held, which is how a whole stack goes in
// without clicking for each piece of it. But when the last of it is in, the hand is empty - and a
// click with an empty hand takes something out. So a click that goes the other way from the one
// before it only counts once the button has been let go of.
public class CargoClicks {
    // a held button clicks every four ticks. (A little more, for a click that comes late.)
    private static final long SAME_PRESS = 6L;

    private UUID clicker = null;
    private long clickedAt;
    private boolean wentIn;

    // whether a click counts. `in` is whether it puts something into the car.
    public boolean counts(Player player, boolean in) {
        long now = player.level().getGameTime();
        boolean samePress = player.getUUID().equals(this.clicker) && now - this.clickedAt <= SAME_PRESS;
        this.clicker = player.getUUID();
        this.clickedAt = now;
        if (samePress && in != this.wentIn) return false;

        this.wentIn = in;
        return true;
    }

    // Puts a stack into a player's inventory, and drops what there is no room for next to them. It
    // goes on top of what they have of it first, then into free places. The place in their hand is
    // the last to be used: with something in it, the next click would put that into the car.
    public static void give(Player player, ItemStack stack) {
        Inventory inventory = player.getInventory();
        int places = inventory.items.size(), hand = inventory.selected;

        for (int place = 0; place < places && !stack.isEmpty(); place++) {
            ItemStack there = inventory.items.get(place);
            if (!there.isStackable() || !ItemStack.isSameItemSameTags(there, stack)) continue;
            int room = Math.min(there.getMaxStackSize(), inventory.getMaxStackSize()) - there.getCount();
            if (room > 0) {
                there.grow(stack.split(room).getCount());
                there.setPopTime(5);
            }
        }

        for (int i = 0; i <= places && !stack.isEmpty(); i++) {
            int place = i < places ? i : hand;
            if ((place == hand && i < places) || !inventory.items.get(place).isEmpty()) continue;
            ItemStack placed = stack.split(stack.getMaxStackSize());
            placed.setPopTime(5);
            inventory.items.set(place, placed);
        }

        inventory.setChanged();
        while (!stack.isEmpty()) player.drop(stack.split(stack.getMaxStackSize()), false);
    }
}
