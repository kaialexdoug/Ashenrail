package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.Cargo;
import com.ashenlight.ashenrail.CargoClicks;
import com.ashenlight.ashenrail.CargoSpill;
import com.ashenlight.ashenrail.NoticeMessage;
import com.ashenlight.ashenrail.RiderSight;
import com.ashenlight.ashenrail.TankCarParts;
import com.ashenlight.ashenrail.TankLiquid;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.TANK_CAR_ITEMS;

// A tank car: it holds ten buckets of one liquid, whatever that is (see TankLiquid). A click with
// a full bucket or bottle empties it into the tank, and a click with an empty one fills it again.
public class TankCar extends TrainCar implements Cargo {
    // in the units of the steam locomotive's boiler
    public static final int MAX_UNITS = 10 * TankLiquid.UNITS_IN_BUCKET;

    private static final EntityDataAccessor<CompoundTag> LIQUID = SynchedEntityData.defineId(TankCar.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> UNITS = SynchedEntityData.defineId(TankCar.class, EntityDataSerializers.INT);

    private static final Component FULL = Component.translatable("message.ashenrail.tank_car.full");
    private static final Component NO_ROOM = Component.translatable("message.ashenrail.tank_car.no_room");
    private static final Component ONE_KIND = Component.translatable("message.ashenrail.tank_car.one_kind");
    private static final Component NOT_ENOUGH = Component.translatable("message.ashenrail.tank_car.not_enough");
    private static final Component INVALID = Component.translatable("message.ashenrail.tank_car.invalid");

    private final CargoClicks clicks = new CargoClicks();

    // (the liquid, and what it was read from)
    private TankLiquid liquid = TankLiquid.NONE;
    private CompoundTag liquidTag = null;

    public TankCar(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(LIQUID, new CompoundTag());
        this.entityData.define(UNITS, 0);
    }

    // ---- what is in it ---------------------------------------------------------------------

    public TankLiquid getLiquid() {
        CompoundTag tag = this.entityData.get(LIQUID);
        if (tag != this.liquidTag) {
            this.liquid = TankLiquid.load(tag);
            this.liquidTag = tag;
        }
        return this.liquid;
    }

    @Override
    public int getCargoAmount() {
        return this.entityData.get(UNITS);
    }

    @Override
    public int getCargoRoom() {
        return MAX_UNITS;
    }

    @Override
    public Component getCargoName() {
        return this.getLiquid().isNone() ? null : this.getLiquid().getName();
    }

    public void setLiquid(TankLiquid liquid, int units) {
        units = liquid.isNone() ? 0 : Mth.clamp(units, 0, MAX_UNITS);
        if (units == 0) liquid = TankLiquid.NONE;
        // (what it is only has to be sent when it changes)
        if (!liquid.isSame(this.getLiquid())) this.entityData.set(LIQUID, liquid.save());
        this.entityData.set(UNITS, units);
    }

    @Override
    public InteractionResult fill(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        // (there is a hole in a wreck)
        if (held.isEmpty() || this.isDerailed()) return null;

        TankLiquid.Poured poured = TankLiquid.pour(held);
        if (poured != null) return this.pourIn(player, hand, held, poured);

        TankLiquid.Drawn drawn = this.getLiquid().draw(held, this.getCargoAmount());
        if (drawn != null) return this.drawOut(player, hand, held, drawn);

        // (something in the other hand is not meant for it)
        return hand == InteractionHand.OFF_HAND ? null : this.refuse(player, INVALID);
    }

    // one that has derailed leaks, where it comes to rest
    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.isAddedToWorld() && this.isDerailed() && this.getCargoAmount() > 0 && this.isAtRest()) CargoSpill.tank(this);
    }

    private InteractionResult refuse(Player player, Component why) {
        NoticeMessage.show(player, why);
        return InteractionResult.CONSUME;
    }

    private InteractionResult pourIn(Player player, InteractionHand hand, ItemStack held, TankLiquid.Poured poured) {
        // (the click that goes on while the button is held, after a bucket has been filled)
        if (!this.level().isClientSide && !this.clicks.counts(player, true)) return InteractionResult.CONSUME;

        int room = MAX_UNITS - this.getCargoAmount();
        if (!this.getLiquid().isNone() && !this.getLiquid().isSame(poured.liquid())) return this.refuse(player, ONE_KIND);
        if (room <= 0) return this.refuse(player, FULL);
        if (poured.units() > room) return this.refuse(player, NO_ROOM);

        if (!this.level().isClientSide) {
            this.setLiquid(poured.liquid(), this.getCargoAmount() + poured.units());
            if (!player.getAbilities().instabuild) this.swap(player, hand, held, poured.left());
            this.splash(SoundEvents.BUCKET_EMPTY);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private InteractionResult drawOut(Player player, InteractionHand hand, ItemStack held, TankLiquid.Drawn drawn) {
        // (and the one that goes on after a bucket has been emptied)
        if (!this.level().isClientSide && !this.clicks.counts(player, false)) return InteractionResult.CONSUME;
        if (drawn.units() <= 0) return this.refuse(player, NOT_ENOUGH);

        if (!this.level().isClientSide) {
            this.setLiquid(this.getLiquid(), this.getCargoAmount() - drawn.units());
            this.swap(player, hand, held, drawn.full());
            this.splash(SoundEvents.BUCKET_FILL);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // One of what is in the hand becomes something else. (If it was not the only one, that goes into
    // the inventory, and in creative mode it does when there is none of it there yet.)
    private void swap(Player player, InteractionHand hand, ItemStack held, ItemStack other) {
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, other));
    }

    // (the sound of filling the boiler)
    private void splash(SoundEvent sound) {
        this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(), sound, SoundSource.NEUTRAL, 1.0f, 1.0f);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        if (this.getLiquid().isNone()) return;
        compoundTag.put("Liquid", this.getLiquid().save());
        compoundTag.putInt("LiquidUnits", this.getCargoAmount());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.setLiquid(TankLiquid.load(compoundTag.getCompound("Liquid")), compoundTag.getInt("LiquidUnits"));
    }

    // (what is in it is spilt)
    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(TANK_CAR_ITEMS.get(this.getColor()).get()));
    }

    // ---- what it is ------------------------------------------------------------------------

    // its tank is painted. black is the colour its plain names belong to.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.BLACK;
    }

    @Override
    public String getTextureId() {
        return coloredId("tank_car", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "tank_car";
    }

    // (see RiderSight)
    @Override
    public boolean isPickable() {
        return super.isPickable() && !RiderSight.looksPast(this);
    }

    // nobody rides on it
    @Override
    public int getSeatCount() {
        return 0;
    }

    @Override
    public double getBogieOffset() {
        return TankCarParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return TankCarParts.AXLE_OFFSETS;
    }

    @Override
    public double getWheelRadius() {
        return TankCarParts.WHEEL_RADIUS;
    }

    // (as long as the locomotives: its couplers are placed by this)
    @Override
    public double getCarLength() {
        return 4.0d;
    }

    // (the top of the tank. The dome is a little higher.)
    @Override
    public double getCarHeight() {
        return 2.2d;
    }

    @Override
    public double getCarWidth() {
        return 1.5d;
    }

    // What the rain falls on (see the covers in TrainCar): the tank. It is this high where it is
    // widest. Nearer to its middle it is higher, and the rain is out of sight inside it.
    private static final List<Cover> COVERS = List.of(
            Cover.ofModel(-28.0d, 28.0d, 11.0d, 28.5d));

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }
}
