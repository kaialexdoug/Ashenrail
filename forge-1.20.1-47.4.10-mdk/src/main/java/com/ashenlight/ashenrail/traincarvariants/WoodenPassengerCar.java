package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.CarWood;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.WOODEN_PASSENGER_CAR_ITEMS;

// An old wooden passenger car, of any wood (see CarWood). The wood belongs to the car, as the colour does to
// the others: it is saved with it, and known on clients, which pick the texture by it. It cannot be dyed.
public class WoodenPassengerCar extends PassengerCar {
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(WoodenPassengerCar.class, EntityDataSerializers.INT);

    public WoodenPassengerCar(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WOOD, CarWood.OAK.ordinal());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(CarWood.byId(tag.getString("Wood")).ordinal());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Wood", this.getWood().id());
    }

    public CarWood getWood() {
        return CarWood.byNumber(this.entityData.get(WOOD));
    }

    @Override
    public int getVariant() {
        return this.getWood().ordinal();
    }

    @Override
    public void setVariant(int variant) {
        this.entityData.set(WOOD, CarWood.byNumber(variant).ordinal());
    }

    @Override
    public DyeColor getMapColor() {
        return this.getWood().nearest;
    }

    @Override
    public String getTextureId() {
        return this.getWood().carId();
    }

    @Override
    public String getModelId() {
        return "wooden_passenger_car";
    }

    // what the rain falls on (see the covers in TrainCar)
    private static final List<Cover> COVERS = List.of(
            Cover.ofModel(-32.0d, 32.0d, 13.0d, 37.0d),    // the edge of the roof, which stands out all round
            Cover.ofModel(-30.0d, 30.0d, 8.0d, 39.0d));    // and its arch

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(WOODEN_PASSENGER_CAR_ITEMS.get(this.getWood()).get()));
    }
}
