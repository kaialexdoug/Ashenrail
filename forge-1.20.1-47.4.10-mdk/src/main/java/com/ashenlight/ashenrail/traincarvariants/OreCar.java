package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.Cargo;
import com.ashenlight.ashenrail.CargoClicks;
import com.ashenlight.ashenrail.CargoSpill;
import com.ashenlight.ashenrail.NoticeMessage;
import com.ashenlight.ashenrail.OreCarModel;
import com.ashenlight.ashenrail.OreCarParts;
import com.ashenlight.ashenrail.RiderSight;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import static com.ashenlight.ashenrail.AshenRail.ORE_CAR_ITEMS;

import java.util.List;

// The ore car: a tub that holds a lot of one thing, whatever block or item that is.
//
// A click with something puts one of it in, and a click with an empty hand takes one out. Crouching,
// it is the whole stack that goes in, and everything that comes out. What is in it can be seen: one
// of twelve layers, each a little higher than the last, that look like what they are made of (see
// OreCarModel and CargoPile).
public class OreCar extends TrainCar implements Cargo {
    // how many layers there are to see, how many pieces each of them is, and the most it holds
    public static final int LAYERS = 12;
    private static final int PIECES_IN_LAYER = 156;
    public static final int MAX_CARGO = LAYERS * PIECES_IN_LAYER;

    // what is in it (one piece of it, or nothing), and how many there are
    private static final EntityDataAccessor<ItemStack> CARGO = SynchedEntityData.defineId(OreCar.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> CARGO_COUNT = SynchedEntityData.defineId(OreCar.class, EntityDataSerializers.INT);

    private static final Component FULL = Component.translatable("message.ashenrail.ore_car.full");
    private static final Component ONE_KIND = Component.translatable("message.ashenrail.ore_car.one_kind");

    // how low the gravel that is heard when something goes in is played: as low as the tender's coal
    private static final float CARGO_PITCH = 0.5f;

    private final CargoClicks clicks = new CargoClicks();

    public OreCar(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CARGO, ItemStack.EMPTY);
        this.entityData.define(CARGO_COUNT, 0);
    }

    // ---- what is in it ---------------------------------------------------------------------

    // one piece of it, or an empty stack
    public ItemStack getCargo() {
        return this.entityData.get(CARGO);
    }

    @Override
    public int getCargoAmount() {
        return this.entityData.get(CARGO_COUNT);
    }

    @Override
    public int getCargoRoom() {
        return MAX_CARGO;
    }

    @Override
    public Component getCargoName() {
        return this.getCargo().isEmpty() ? null : this.getCargo().getHoverName();
    }

    public void setCargo(ItemStack piece, int count) {
        count = piece.isEmpty() ? 0 : Mth.clamp(count, 0, MAX_CARGO);
        // (what it is only has to be sent when it changes)
        if (count == 0) {
            if (!this.getCargo().isEmpty()) this.entityData.set(CARGO, ItemStack.EMPTY);
        } else if (!ItemStack.isSameItemSameTags(piece, this.getCargo())) {
            this.entityData.set(CARGO, piece.copyWithCount(1));
        }
        this.entityData.set(CARGO_COUNT, count);
    }

    // which layer is seen: 0 for none, 1 for 1 to 156 pieces, 2 for 157 to 312, up to 12
    public int getCargoLayer() {
        return Mth.ceil(this.getCargoAmount() / (float) PIECES_IN_LAYER);
    }

    // (only the main hand fills it and empties it: with something in the other hand, a click with an
    // empty one would do both)
    @Override
    public InteractionResult fill(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || this.isDerailed()) return null;
        ItemStack held = player.getItemInHand(hand);
        return held.isEmpty() ? this.takeOut(player) : this.putIn(player, held);
    }

    private InteractionResult putIn(Player player, ItemStack held) {
        // (a dye paints the car. One of the colour it has already does nothing, and is not cargo.)
        if (held.getItem() instanceof DyeItem) return null;

        boolean sameKind = this.getCargo().isEmpty() || ItemStack.isSameItemSameTags(held, this.getCargo());
        int room = MAX_CARGO - this.getCargoAmount();
        if (this.level().isClientSide) return sameKind && room > 0 ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
        if (!this.clicks.counts(player, true)) return InteractionResult.CONSUME;

        if (!sameKind || room <= 0) {
            NoticeMessage.show(player, sameKind ? FULL : ONE_KIND);
            return InteractionResult.CONSUME;
        }

        int pieces = player.isSecondaryUseActive() ? Math.min(held.getCount(), room) : 1;
        this.setCargo(held, this.getCargoAmount() + pieces);
        if (!player.getAbilities().instabuild) held.shrink(pieces);
        this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(),
                SoundEvents.GRAVEL_PLACE, SoundSource.NEUTRAL, 1.0f, CARGO_PITCH);
        return InteractionResult.CONSUME;
    }

    private InteractionResult takeOut(Player player) {
        if (this.getCargoAmount() <= 0) return null;
        if (this.level().isClientSide) return InteractionResult.SUCCESS;
        if (!this.clicks.counts(player, false)) return InteractionResult.CONSUME;

        ItemStack piece = this.getCargo();
        int pieces = player.isSecondaryUseActive() ? this.getCargoAmount() : 1;
        this.setCargo(piece, this.getCargoAmount() - pieces);
        CargoClicks.give(player, piece.copyWithCount(pieces));
        this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.2f, 1.4f);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        if (this.getCargo().isEmpty()) return;
        compoundTag.put("Cargo", this.getCargo().save(new CompoundTag()));
        compoundTag.putInt("CargoCount", this.getCargoAmount());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.setCargo(ItemStack.of(compoundTag.getCompound("Cargo")), compoundTag.getInt("CargoCount"));
    }

    // what is in it falls out with it
    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(ORE_CAR_ITEMS.get(this.getColor()).get()));
        this.takeContents().forEach(this::spawnAtLocation);
    }

    @Override
    public List<ItemStack> takeContents() {
        List<ItemStack> pieces = inStacks(this.getCargo(), this.getCargoAmount());
        this.setCargo(ItemStack.EMPTY, 0);
        return pieces;
    }

    // ---- what it is ------------------------------------------------------------------------

    // Its tub is painted. Gray is the colour its plain names belong to: the dark iron it was
    // before it came in colours.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.GRAY;
    }

    @Override
    public String getTextureId() {
        return coloredId("ore_car", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "ore_car";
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
    public void tick() {
        super.tick();
        // what is in one that derails falls out
        if (!this.level().isClientSide && this.isAddedToWorld() && this.isDerailed() && this.getCargoAmount() > 0) CargoSpill.ore(this);

        // (somebody could, once, and may have been sitting in it when the world was saved)
        if (!this.level().isClientSide && this.isVehicle()) this.ejectPassengers();
    }

    @Override
    public double getWheelRadius() {
        return OreCarModel.WHEEL_RADIUS;
    }

    @Override
    public double getBogieOffset() {
        return OreCarParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return OreCarParts.AXLE_OFFSETS;
    }

    @Override
    public double getCarLength() {
        // (the length of its tub, end to end)
        return 2.5d;
    }

    @Override
    public double getCarHeight() {
        return 1.7d;
    }

    @Override
    public double getCarWidth() {
        return 1.5d;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }
}
