package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.AshenRail;
import com.ashenlight.ashenrail.ElectricLocomotiveParts;
import com.ashenlight.ashenrail.EngineSet;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.ELECTRIC_LOCOMOTIVE_ITEMS;
import static com.ashenlight.ashenrail.AshenRail.SINGLE_CAB_ELECTRIC_LOCOMOTIVE_ITEMS;

// A boxcab electric locomotive: a cab at each end with the machine room between them, two
// bogies, and a motor hum instead of smoke. It takes its power from the third rail of powered
// train track.
//
// There is one with a single cab as well: in place of the other cab its machine room goes on to a flat
// rear wall with a door in it. In everything else the two are alike.
public class ElectricLocomotive extends TrainCar {
    private static final EntityDataAccessor<Boolean> SINGLE_CAB = SynchedEntityData.defineId(ElectricLocomotive.class, EntityDataSerializers.BOOLEAN);
    private static final int COLORS = DyeColor.values().length;

    public ElectricLocomotive(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SINGLE_CAB, false);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putBoolean("SingleCab", this.hasSingleCab());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.entityData.set(SINGLE_CAB, compoundTag.getBoolean("SingleCab"));
    }

    public boolean hasSingleCab() {
        return this.entityData.get(SINGLE_CAB);
    }

    // (see TrainBlueprint: first all the colours with two cabs, then those with one)
    @Override
    public int getVariant() {
        return super.getVariant() + (this.hasSingleCab() ? COLORS : 0);
    }

    @Override
    public void setVariant(int variant) {
        super.setVariant(variant % COLORS);
        this.entityData.set(SINGLE_CAB, variant >= COLORS);
    }

    @Override
    protected Component getTypeName() {
        return this.hasSingleCab() ? Component.translatable("entity.ashenrail.single_cab_electric_locomotive") : super.getTypeName();
    }

    // the lower half of its body is painted. gray is the colour its plain names belong to.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.GRAY;
    }

    @Override
    public String getTextureId() {
        return coloredId(this.getModelId(), this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return this.hasSingleCab() ? "single_cab_electric_locomotive" : "electric_locomotive";
    }

    // A seat in each cab: number 0 in the front one, number 1 in the rear one, where the
    // driver looks out of the other windscreen. Right-clicking an end of the locomotive puts
    // you in the cab at that end. (With a single cab there is only number 0.)
    @Override
    public int getSeatCount() {
        return this.hasSingleCab() ? 1 : 2;
    }

    @Override
    public Vec3 getSeatOffset(int seat) {
        double z = (seat == 0) ? ElectricLocomotiveParts.SEAT_OFFSET : -ElectricLocomotiveParts.SEAT_OFFSET;
        return new Vec3(0.0d, ElectricLocomotiveParts.SEAT_HEIGHT, z);
    }

    @Override
    public Vec3 getSeatOffset() {
        return getSeatOffset(0);
    }

    @Override
    public boolean seatFacesBackward(int seat) {
        return seat == 1;
    }

    // it rides on two bogies that follow the track by themselves
    @Override
    public double getBogieOffset() {
        return ElectricLocomotiveParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return ElectricLocomotiveParts.AXLE_OFFSETS;
    }

    @Override
    public double getWheelRadius() {
        return ElectricLocomotiveParts.WHEEL_RADIUS;
    }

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
            Cover.ofModel(-30.0d, 30.0d, 11.5d, 38.0d));   // the roof, and the windscreen that slopes down from each end of it

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    // there is a lamp on the ceiling of each cab
    @Override
    public boolean hasInteriorLights() {
        return true;
    }

    @Override
    public boolean isLocomotive() {
        return true;
    }

    @Override
    public double getTopSpeed() {
        return 60.0d * KMH;
    }

    // It can only be switched on while it stands on powered train track that is live - under
    // its middle or under either bogie - and it is switched off the moment it has none of
    // that under it: run off the powered track, or the redstone gone from it.
    @Override
    public boolean hasPowerSupply() {
        return this.touchesLiveTrack();
    }

    @Override
    public void tick() {
        super.tick();

        // (the car has just looked whether it has power under it)
        if (!this.level().isClientSide && this.isPowered() && !this.isSupplied()) {
            this.switchPower(false);

            for (Entity rider : this.getPassengers()) {
                if (rider instanceof Player player && this.isDriver(rider)) {
                    player.displayClientMessage(Component.translatable("message.ashenrail.power.lost"), true);
                }
            }
        }
    }

    // the motor sound is played by EngineSounds, on the client
    @Override
    public boolean hasEngineSound() {
        return true;
    }

    // its motors: the recordings of a train on the Joetsu line
    @Override
    public EngineSet getEngineSet() {
        return EngineSet.JOETSU;
    }

    // its horn is a two-tone air horn
    @Override
    public SoundEvent getHornSound() {
        return AshenRail.ELECTRIC_HORN_SOUND.get();
    }

    @Override
    public void dropCarItem() {
        ItemStack stackToDrop = new ItemStack((this.hasSingleCab() ? SINGLE_CAB_ELECTRIC_LOCOMOTIVE_ITEMS : ELECTRIC_LOCOMOTIVE_ITEMS).get(this.getColor()).get());
        this.spawnAtLocation(stackToDrop);
    }
}
