package com.ashenlight.ashenrail;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

// The menu of a train assembler: the player's own things, and what there is to know about the assembler
// and the train on its plates (see AssemblerLook), which the server sends whenever it changes. Which car
// is looked at is the screen's business alone (see TrainAssemblerScreen); what is pressed there is sent as
// an AssemblerRequest.
public class TrainAssemblerMenu extends AbstractContainerMenu {
    // where the places are on the panel (its picture is made to fit: model_tools/TrainAssemblerBuilder.java)
    public static final int INVENTORY_X = 179, INVENTORY_Y = 156, HOTBAR_Y = 214;

    private static final int HOTBAR_START = 27, END = HOTBAR_START + 9;
    // the server looks this often, in ticks (and right after something was pressed)
    private static final int LOOK_EVERY = 4;

    // (null on clients, which are told what they need)
    private final TrainAssemblerBlockEntity assembler;
    private final Player player;
    private AssemblerLook look;
    private int lookIn = LOOK_EVERY;

    // a client's: it is told how things look right away
    public TrainAssemblerMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, null, AssemblerLook.read(buffer));
    }

    // the server's. (The look is the one that was sent with the menu: see TrainAssemblerBlock.use.)
    public TrainAssemblerMenu(int id, Inventory inventory, TrainAssemblerBlockEntity assembler, AssemblerLook look) {
        super(AshenRail.TRAIN_ASSEMBLER_MENU.get(), id);
        this.assembler = assembler;
        this.player = inventory.player;
        this.look = look;

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                this.addSlot(new Slot(inventory, 9 + row * 9 + column, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            this.addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, HOTBAR_Y));
        }
    }

    public TrainAssemblerBlockEntity getAssembler() {
        return this.assembler;
    }

    public AssemblerLook getLook() {
        return this.look;
    }

    // a client is told
    public void setLook(AssemblerLook look) {
        this.look = look;
    }

    // server: something was pressed, and whoever pressed it sees what came of it at once
    public void lookAgain() {
        this.lookIn = 0;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (this.assembler == null || this.assembler.isRemoved() || --this.lookIn > 0) return;
        this.lookIn = LOOK_EVERY;

        AssemblerLook now = this.assembler.look();
        if (now.equals(this.look) || !(this.player instanceof ServerPlayer viewer)) return;
        this.look = now;
        NetworkPacket.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new AssemblerLook.Message(this.containerId, now));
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
