package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.AshenRail;
import com.ashenlight.ashenrail.NoticeMessage;
import com.ashenlight.ashenrail.SteamLocomotiveModel;
import com.ashenlight.ashenrail.SteamLocomotiveParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.STEAM_LOCOMOTIVE_ITEMS;

public class SteamLocomotive extends TrainCar {
    // the water in the boiler, in units
    private static final EntityDataAccessor<Integer> WATER = SynchedEntityData.defineId(SteamLocomotive.class, EntityDataSerializers.INT);
    // how much longer what is in the fire burns, and how long it burns in all, in seconds
    private static final EntityDataAccessor<Integer> FIRE_LEFT = SynchedEntityData.defineId(SteamLocomotive.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FIRE_TOTAL = SynchedEntityData.defineId(SteamLocomotive.class, EntityDataSerializers.INT);

    public SteamLocomotive(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(WATER, 0);
        this.entityData.define(FIRE_LEFT, 0);
        this.entityData.define(FIRE_TOTAL, 0);
    }

    // ---- the fire and the water ------------------------------------------------------------
    //
    // The locomotive runs on a fire that boils water. It has no power switch: with water in its
    // boiler and something to burn it is ready to go, and when either runs out its lever goes back
    // to neutral and stays there.
    //
    // It burns anything that a furnace burns, one piece after another, each for as long as it
    // burns in a furnace: 80 seconds for a piece of coal. The next piece is taken from the
    // fuel's place in the train menu, or, if there is none, from the tender behind (see stoke).
    // The boiler holds six buckets of water, 20 units each, and uses a unit for every 80 seconds
    // that the fire burns.
    //
    // All of that is only used up while the lever is on power, P1 to P5. On neutral and on the
    // brake the fire stays lit and can be seen to burn, but what is in it does not get less, and it
    // goes on from there when the lever is on power again.

    public static final int UNITS_IN_BUCKET = 20;
    public static final int MAX_WATER = 6 * UNITS_IN_BUCKET;
    // how many ticks of fire use up a unit of water
    private static final int TICKS_PER_WATER = 80 * 20;
    // How many ticks a unit of coal out of a tender burns: 90 seconds. (That is more than a piece
    // of coal's 80, because a block of coal burns for 800 seconds, and it is nine units.)
    private static final int TENDER_COAL_TICKS = 90 * 20;

    private static final Component BOILER_FULL = Component.translatable("message.ashenrail.boiler.full");

    // the fuel's place in the train menu
    private final SimpleContainer fuel = new SimpleContainer(1);
    // server: how many ticks what is in the fire has left, and how many it had in all
    private int burnLeft = 0;
    private int burnTotal = 0;
    // server: how many ticks the fire has burned since the last unit of water was used up
    private int burnedOnWater = 0;
    // server: whether it was using fuel a tick ago (null: it has not ticked yet)
    private Boolean wasUsingFuel = null;

    public Container getFuel() {
        return this.fuel;
    }

    public int getWater() {
        return this.entityData.get(WATER);
    }

    public void setWater(int units) {
        this.entityData.set(WATER, Mth.clamp(units, 0, MAX_WATER));
    }

    // (in a wreck it is out, and the headlight with it)
    public boolean isFireLit() {
        return this.getFireLeft() > 0 && !this.isDerailed();
    }

    @Override
    public boolean hasPowerSwitch() {
        return false;
    }

    // Whoever sits in the cab has their eyes inside the locomotive, and the game would take it for
    // what they point at wherever they look. Their crosshair goes past it instead, to the tender and
    // its chute behind them, and what they hold is used (see ServerEvents).
    @Override
    public boolean isPickable() {
        for (Entity rider : this.getPassengers()) {
            if (rider instanceof Player player && player.isLocalPlayer()) return false;
        }
        return super.isPickable();
    }

    // whether it is using up fuel and water now. Known on clients too.
    public boolean isUsingFuel() {
        return this.isPowered() && this.getLever() > 0;
    }

    // in seconds, for the train menu
    public int getFireLeft() {
        return this.entityData.get(FIRE_LEFT);
    }

    public int getFireTotal() {
        return this.entityData.get(FIRE_TOTAL);
    }

    // how many ticks one of these burns in a furnace, or 0 for something that is no fuel
    public static int burnTime(ItemStack stack) {
        return stack.isEmpty() ? 0 : ForgeHooks.getBurnTime(stack, RecipeType.SMELTING);
    }

    // The tender that can feed the fire: one coupled right behind the locomotive, with its chute
    // toward it (the chute is at a tender's nose). Null if there is none. Known on clients too.
    public Tender getTenderBehind() {
        return this.getCoupledCar(false) instanceof Tender tender && tender.getCoupledCar(true) == this ? tender : null;
    }

    // (coal only comes out of the tender while its chute is open)
    private boolean hasMoreFuel() {
        if (burnTime(this.fuel.getItem(0)) > 0) return true;
        Tender tender = this.getTenderBehind();
        return tender != null && tender.isChuteOpen() && tender.getCoal() > 0;
    }

    @Override
    public boolean hasPowerSupply() {
        return this.getWater() > 0 && (this.burnLeft > 0 || this.hasMoreFuel());
    }

    // (clients do not know what is in the fuel's place. they know that something is missing, and
    // whether it is the water.)
    @Override
    public Component getNoPowerMessage() {
        if (this.isDerailed()) return super.getNoPowerMessage();
        if (this.getWater() <= 0) return Component.translatable("message.ashenrail.power.no_water");

        Tender tender = this.getTenderBehind();
        boolean shutIn = tender != null && !tender.isChuteOpen() && tender.getCoal() > 0;
        return Component.translatable(shutIn ? "message.ashenrail.power.chute_closed" : "message.ashenrail.power.no_fuel");
    }

    // server: puts the next piece of fuel on the fire, if there is any
    private void stoke() {
        ItemStack stack = this.fuel.getItem(0);
        int ticks = burnTime(stack);
        if (ticks > 0) {
            // (as a furnace does it: a bucket of lava leaves the bucket behind)
            if (stack.hasCraftingRemainingItem()) this.fuel.setItem(0, stack.getCraftingRemainingItem());
            else this.fuel.removeItem(0, 1);
        } else {
            Tender tender = this.getTenderBehind();
            if (tender == null || !tender.isChuteOpen() || !tender.takeCoal()) return;
            ticks = TENDER_COAL_TICKS;
        }
        this.burnLeft = ticks;
        this.burnTotal = ticks;
    }

    // server, every tick while the lever is on power
    private void burn() {
        if (this.getWater() <= 0) return;
        if (this.burnLeft <= 0) this.stoke();
        if (this.burnLeft <= 0) return;

        this.burnLeft--;
        if (++this.burnedOnWater >= TICKS_PER_WATER) {
            this.burnedOnWater = 0;
            this.setWater(this.getWater() - 1);
        }
        // (the next piece goes on in the same tick, so that the fire does not go out in between)
        if (this.burnLeft <= 0) this.stoke();
    }

    // The fire flares up with a whoosh when the locomotive begins to use fuel, and dies down with a
    // deeper, softer one when it stops. (While it is lit it is heard to burn: see FireboxSound.)
    private static final float FLARE_UP_PITCH = 0.65f, FLARE_UP_VOLUME = 0.8f;
    private static final float DIE_DOWN_PITCH = 0.5f, DIE_DOWN_VOLUME = 0.5f;

    // server, every tick (the sounds go along with the locomotive, and not with the spot they began at)
    private void soundOfTheFire() {
        boolean using = this.isUsingFuel();
        if (this.wasUsingFuel != null && this.wasUsingFuel != using) {
            this.level().playSound(null, this, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL,
                    using ? FLARE_UP_VOLUME : DIE_DOWN_VOLUME, using ? FLARE_UP_PITCH : DIE_DOWN_PITCH);
        }
        this.wasUsingFuel = using;
    }

    private void tellFire() {
        this.entityData.set(FIRE_LEFT, Mth.positiveCeilDiv(this.burnLeft, 20));
        this.entityData.set(FIRE_TOTAL, Mth.positiveCeilDiv(this.burnTotal, 20));
    }

    // A click with a bucket of water empties it into the boiler, as long as there is any room.
    // (Its driver cannot click the locomotive they are sitting in: for them, using the bucket
    // does it. See ServerEvents.)
    @Override
    public InteractionResult fill(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.WATER_BUCKET)) return null;

        if (this.getWater() >= MAX_WATER) {
            NoticeMessage.show(player, BOILER_FULL);
            return InteractionResult.CONSUME;
        }
        if (!this.level().isClientSide) player.setItemInHand(hand, this.pour(player, held));
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public ItemStack pour(Player player, ItemStack bucket) {
        if (!bucket.is(Items.WATER_BUCKET) || this.getWater() >= MAX_WATER) return bucket;
        this.setWater(this.getWater() + UNITS_IN_BUCKET);
        this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 1.0f, 1.0f);
        return player.getAbilities().instabuild ? bucket : new ItemStack(Items.BUCKET);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putInt("Water", this.getWater());
        compoundTag.putInt("BurnLeft", this.burnLeft);
        compoundTag.putInt("BurnTotal", this.burnTotal);
        compoundTag.putInt("BurnedOnWater", this.burnedOnWater);
        if (!this.fuel.getItem(0).isEmpty()) compoundTag.put("Fuel", this.fuel.getItem(0).save(new CompoundTag()));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.setWater(compoundTag.getInt("Water"));
        this.burnLeft = compoundTag.getInt("BurnLeft");
        this.burnTotal = compoundTag.getInt("BurnTotal");
        this.burnedOnWater = compoundTag.getInt("BurnedOnWater");
        this.fuel.setItem(0, ItemStack.of(compoundTag.getCompound("Fuel")));
        this.tellFire();
    }

    // ---- what it is ------------------------------------------------------------------------

    // red is the colour it was first painted, and the one its plain names belong to
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.RED;
    }

    @Override
    public String getTextureId() {
        return coloredId("steam_locomotive", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "steam_locomotive";
    }

    @Override
    public Vec3 getSeatOffset() {
        return new Vec3(0.0d, 0.4d, -1.1d);
    }

    @Override
    public double getWheelRadius() {
        return SteamLocomotiveModel.WHEEL_RADIUS;
    }

    // the front bogie is the single axle with small wheels, the rear one the two big axles
    @Override
    public double getBogieOffset() {
        return SteamLocomotiveParts.FRONT_BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return SteamLocomotiveParts.AXLE_OFFSETS;
    }

    @Override
    public double getRearBogieOffset() {
        return SteamLocomotiveParts.REAR_BOGIE_OFFSET;
    }

    @Override
    public double getCarLength() {
        return 3.0d;
    }

    @Override
    public double getCarHeight() {
        return 2.4d;
    }

    @Override
    public double getCarWidth() {
        return 1.5d;
    }

    // what the rain falls on (see the covers in TrainCar)
    private static final List<Cover> COVERS = List.of(
            Cover.ofModel(-26.0d, -5.0d, 9.5d, 38.0d),   // the roof of the cab
            Cover.ofModel(-5.0d, 24.0d, 6.0d, 26.0d));   // the boiler

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    @Override
    public boolean isLocomotive() {
        return true;
    }

    @Override
    public double getTopSpeed() {
        return 30.0d * KMH;
    }

    // its horn is a steam whistle
    @Override
    public SoundEvent getHornSound() {
        return AshenRail.STEAM_WHISTLE_SOUND.get();
    }

    // a whistle sounds flat until the steam is up, and sinks again as it dies away
    @Override
    public float getHornFlat() {
        return 0.14f;
    }

    @Override
    public void dropCarItem() {
        ItemStack stackToDrop = new ItemStack(STEAM_LOCOMOTIVE_ITEMS.get(this.getColor()).get());
        this.spawnAtLocation(stackToDrop);
        // and the fuel that was waiting in it
        this.takeContents().forEach(this::spawnAtLocation);
    }

    @Override
    public List<ItemStack> takeContents() {
        ItemStack waiting = this.fuel.removeItemNoUpdate(0);
        return waiting.isEmpty() ? List.of() : List.of(waiting);
    }

    // What comes out of the chimney (see SteamPuffParticle): dark smoke while the locomotive is
    // pulling, and a jet of light gray steam for as long as the whistle is blown. The smoke
    // comes in puffs, one with every huff and at the very moment of it (SteamChuff, which makes
    // the huffs, asks for them), and none in between. Both leave the chimney fast - at these
    // speeds, in blocks per tick - and are slowed down by the air: the smoke then drifts on up
    // for a few blocks before it fades, the steam hangs over the chimney and thins out. The
    // steam comes out three times as fast as the smoke.
    private static final double SMOKE_SPEED = 0.3d;
    private static final double STEAM_SPEED = 0.9d;
    // how many bits of smoke make up one puff
    private static final int SMOKE_PUFF = 5;
    // how many puffs of steam the whistle blows each tick
    private static final int STEAM_PUFFS = 3;

    // where the top of the chimney is
    private Vec3 chimneyTop() {
        Vec3 offset = new Vec3(0.0d, 2.5d, 1.1d);

        double yawRad = Math.toRadians(this.getYRot());

        double rotatedX = offset.x * Math.cos(yawRad) - offset.z * Math.sin(yawRad);
        double rotatedZ = offset.x * Math.sin(yawRad) + offset.z * Math.cos(yawRad);

        return this.position().add(rotatedX, offset.y, rotatedZ);
    }

    // One puff of smoke: a few bits that leave the chimney together, not quite at the same
    // spot or speed, so that they rise as one ball and then spread. (Client only.)
    public void puffSmoke() {
        Vec3 top = chimneyTop();
        for (int i = 0; i < SMOKE_PUFF; i++) {
            this.level().addParticle(
                    AshenRail.CHIMNEY_SMOKE.get(),
                    top.x + (this.random.nextDouble() - 0.5d) * 0.16d,
                    top.y + this.random.nextDouble() * 0.12d,
                    top.z + (this.random.nextDouble() - 0.5d) * 0.16d,
                    (this.random.nextDouble() - 0.5d) * 0.03d,
                    SMOKE_SPEED * (0.85d + this.random.nextDouble() * 0.3d),
                    (this.random.nextDouble() - 0.5d) * 0.03d
            );
        }
    }

    // a jet: nearly straight up, spreading a little, and not all of it at one speed
    public void emitSteam(double speed) {
        Vec3 top = chimneyTop();
        for (int i = 0; i < STEAM_PUFFS; i++) {
            double rise = speed * (0.7d + this.random.nextDouble() * 0.6d);
            this.level().addParticle(
                    AshenRail.WHISTLE_STEAM.get(),
                    top.x + (this.random.nextDouble() - 0.5d) * 0.12d,
                    // (spread over the way one puff travels in a tick, so the jet has no gaps)
                    top.y + this.random.nextDouble() * rise * 0.5d,
                    top.z + (this.random.nextDouble() - 0.5d) * 0.12d,
                    (this.random.nextDouble() - 0.5d) * 0.1d,
                    rise,
                    (this.random.nextDouble() - 0.5d) * 0.1d
            );
        }
    }

    // The top of the firebox's mouth, at the front of the cab: how high it is above the track, and
    // how far from the middle of the locomotive toward its nose. (The smoke starts there, and not
    // in the middle of the fire, which it would hide.)
    private static final double FIREBOX_HEIGHT = 21.8d / 16.0d;
    private static final double FIREBOX_ALONG = -8.8d / 16.0d;
    // a wisp of smoke comes out of it about once in this many ticks
    private static final int FIREBOX_SMOKE_EVERY = 10;

    // client: a little smoke out of the firebox. It leaves with the speed of the locomotive, and
    // so rises in the cab, instead of being left behind at once by one that is moving.
    private void smokeFromFirebox() {
        double yawRad = Math.toRadians(this.getYRot());
        double forwardX = -Math.sin(yawRad), forwardZ = Math.cos(yawRad);
        double aside = (this.random.nextDouble() - 0.5d) * 0.25d;
        this.level().addParticle(ParticleTypes.SMOKE,
                this.getX() + forwardX * FIREBOX_ALONG + forwardZ * aside,
                this.getY() + FIREBOX_HEIGHT + (this.random.nextDouble() - 0.5d) * 0.06d,
                this.getZ() + forwardZ * FIREBOX_ALONG - forwardX * aside,
                this.getX() - this.xo, 0.01d, this.getZ() - this.zo);
    }

    @Override
    public void tick() {
        // (before the car looks whether it has what it needs: see hasPowerSupply)
        if (!this.level().isClientSide && this.isUsingFuel() && !this.isDerailed()) this.burn();

        super.tick();

        if (this.level().isClientSide) {
            // (the chimney's smoke is not made here: it comes with the huffs, from SteamChuff)
            if (this.isHornOn()) emitSteam(STEAM_SPEED);
            if (this.isFireLit() && this.random.nextInt(FIREBOX_SMOKE_EVERY) == 0) smokeFromFirebox();
            return;
        }

        this.tellFire();
        if (this.isUsingFuel() && !this.isSupplied()) {
            // the fuel or the water has run out
            for (Entity rider : this.getPassengers()) {
                if (rider instanceof Player player && this.isDriver(rider)) player.displayClientMessage(this.getNoPowerMessage(), true);
            }
        }
        // ready to go, or not (which puts a lever that is on power back to neutral)
        this.setPowered(this.isSupplied());
        this.soundOfTheFire();
    }
}
