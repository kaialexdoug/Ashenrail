package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.BoxCarParts;
import com.ashenlight.ashenrail.RiderSight;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.BOX_CAR_ITEMS;

// A box car: a chest on two bogies. It has the room of a single chest, and is one as far as the
// game can tell, like a minecart with a chest: hoppers put things in and take them out.
public class BoxCar extends TrainCar implements ContainerEntity {
    private static final int ROWS = 3;

    private final NonNullList<ItemStack> items = NonNullList.withSize(ROWS * 9, ItemStack.EMPTY);
    // (the game's chest vehicles can be filled by chance when they are first opened)
    private ResourceLocation lootTable = null;
    private long lootTableSeed = 0L;

    public BoxCar(EntityType<?> type, Level level) {
        super(type, level);
    }

    // a click opens it, whatever is in the hand
    @Override
    protected InteractionResult fill(Player player, InteractionHand hand) {
        return this.interactWithContainerVehicle(player);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (this.lootTable != null && player.isSpectator()) return null;
        this.unpackChestVehicleLootTable(player);
        return ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        this.addChestVehicleSaveData(compoundTag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.readChestVehicleSaveData(compoundTag);
    }

    // what is in it falls out when it is gone for good (and not when it is only unloaded)
    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide && reason.shouldDestroy()) Containers.dropContents(this.level(), this, this);
        super.remove(reason);
    }

    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(BOX_CAR_ITEMS.get(this.getColor()).get()));
    }

    @Override
    public List<ItemStack> takeContents() {
        List<ItemStack> taken = new ArrayList<>();
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) taken.add(stack);
        }
        this.items.clear();
        return taken;
    }

    // ---- as a chest ------------------------------------------------------------------------

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.getChestVehicleItem(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        return this.removeChestVehicleItem(slot, count);
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return this.removeChestVehicleItemNoUpdate(slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.setChestVehicleItem(slot, stack);
    }

    @Override
    public SlotAccess getSlot(int slot) {
        return this.getChestVehicleSlot(slot);
    }

    @Override
    public void setChanged() {
    }

    @Override
    public boolean stillValid(Player player) {
        return this.isChestVehicleStillValid(player);
    }

    @Override
    public void clearContent() {
        this.clearChestVehicleContent();
    }

    @Override
    public NonNullList<ItemStack> getItemStacks() {
        return this.items;
    }

    @Override
    public void clearItemStacks() {
        this.items.clear();
    }

    @Override
    public ResourceLocation getLootTable() {
        return this.lootTable;
    }

    @Override
    public void setLootTable(ResourceLocation lootTable) {
        this.lootTable = lootTable;
    }

    @Override
    public long getLootTableSeed() {
        return this.lootTableSeed;
    }

    @Override
    public void setLootTableSeed(long seed) {
        this.lootTableSeed = seed;
    }

    // ---- what it is ------------------------------------------------------------------------

    // its walls and its roof are painted. red is the colour its plain names belong to.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.RED;
    }

    @Override
    public String getTextureId() {
        return coloredId("box_car", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "box_car";
    }

    // (see RiderSight)
    @Override
    public boolean isPickable() {
        return super.isPickable() && !RiderSight.looksPast(this);
    }

    // nobody rides in it
    @Override
    public int getSeatCount() {
        return 0;
    }

    @Override
    public double getBogieOffset() {
        return BoxCarParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return BoxCarParts.AXLE_OFFSETS;
    }

    @Override
    public double getWheelRadius() {
        return BoxCarParts.WHEEL_RADIUS;
    }

    // (as long as the locomotives: its couplers are placed by this)
    @Override
    public double getCarLength() {
        return 4.0d;
    }

    @Override
    public double getCarWidth() {
        return 1.5d;
    }

    // what the rain falls on (see the covers in TrainCar)
    private static final List<Cover> COVERS = List.of(
            Cover.ofModel(-31.0d, 31.0d, 12.0d, 38.0d));   // the roof, from end to end

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }
}
