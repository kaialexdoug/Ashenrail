package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.AshenRail;
import com.ashenlight.ashenrail.DieselLocomotiveParts;
import com.ashenlight.ashenrail.EngineSet;
import com.ashenlight.ashenrail.NoticeMessage;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.DIESEL_LOCOMOTIVE_ITEMS;

// A diesel locomotive: a cab at the front, the engine under a long hood behind it, and two
// bogies. Its engine idles while it is switched on and revs while it pulls, its fans turn, and
// a little exhaust comes out of its roof under power. It runs on oil.
public class DieselLocomotive extends TrainCar {
    // the oil in the tank, in units
    private static final EntityDataAccessor<Integer> OIL = SynchedEntityData.defineId(DieselLocomotive.class, EntityDataSerializers.INT);

    public DieselLocomotive(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(OIL, 0);
    }

    // ---- the oil ---------------------------------------------------------------------------
    //
    // Its tank holds as much as the steam locomotive's boiler: six buckets, 20 units each. The engine
    // uses a unit for every 90 seconds that the lever is on power, P1 to P5, and nothing while it
    // idles, as the steam locomotive does. Without oil it cannot be switched on, and it is switched
    // off when the last of it is used up.

    public static final int UNITS_IN_BUCKET = 20;
    public static final int MAX_OIL = 6 * UNITS_IN_BUCKET;
    // how many ticks of pulling use up a unit of oil
    private static final int TICKS_PER_OIL = 90 * 20;

    private static final Component TANK_FULL = Component.translatable("message.ashenrail.oil_tank.full");

    // server: how many ticks the engine has pulled since the last unit of oil was used up
    private int pulledOnOil = 0;

    public int getOil() {
        return this.entityData.get(OIL);
    }

    public void setOil(int units) {
        this.entityData.set(OIL, Mth.clamp(units, 0, MAX_OIL));
    }

    @Override
    public boolean hasPowerSupply() {
        return this.getOil() > 0;
    }

    @Override
    public Component getNoPowerMessage() {
        return this.isDerailed() ? super.getNoPowerMessage() : Component.translatable("message.ashenrail.power.no_oil");
    }

    // server, every tick
    private void useOil() {
        if (!this.isPowered() || this.getLever() <= 0 || this.isDerailed()) return;
        if (++this.pulledOnOil >= TICKS_PER_OIL) {
            this.pulledOnOil = 0;
            this.setOil(this.getOil() - 1);
        }
    }

    // A click with a bucket of oil empties it into the tank, as long as there is any room. (Its
    // driver does it from their seat, wherever they look: see ServerEvents.)
    @Override
    public InteractionResult fill(Player player, InteractionHand hand) {
        if (!player.getItemInHand(hand).is(AshenRail.OIL_BUCKET.get())) return null;

        if (this.getOil() >= MAX_OIL) {
            NoticeMessage.show(player, TANK_FULL);
            return InteractionResult.CONSUME;
        }
        if (!this.level().isClientSide) player.setItemInHand(hand, this.pour(player, player.getItemInHand(hand)));
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public ItemStack pour(Player player, ItemStack bucket) {
        if (!bucket.is(AshenRail.OIL_BUCKET.get()) || this.getOil() >= MAX_OIL) return bucket;
        this.setOil(this.getOil() + UNITS_IN_BUCKET);
        this.level().playSound(null, this.getX(), this.getY() + 1.5d, this.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 1.0f, 1.0f);
        return player.getAbilities().instabuild ? bucket : new ItemStack(Items.BUCKET);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putInt("Oil", this.getOil());
        compoundTag.putInt("PulledOnOil", this.pulledOnOil);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.setOil(compoundTag.getInt("Oil"));
        this.pulledOnOil = compoundTag.getInt("PulledOnOil");
    }

    // ---- what it is ------------------------------------------------------------------------

    // its nose, the band along its sides and its rear end are painted. red is the colour its
    // plain names belong to.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.RED;
    }

    @Override
    public String getTextureId() {
        return coloredId("diesel_locomotive", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "diesel_locomotive";
    }

    // one seat, in the middle of the cab
    @Override
    public Vec3 getSeatOffset() {
        return new Vec3(0.0d, DieselLocomotiveParts.SEAT_HEIGHT, DieselLocomotiveParts.SEAT_OFFSET);
    }

    // it rides on two bogies that follow the track by themselves
    @Override
    public double getBogieOffset() {
        return DieselLocomotiveParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return DieselLocomotiveParts.AXLE_OFFSETS;
    }

    @Override
    public double getWheelRadius() {
        return DieselLocomotiveParts.WHEEL_RADIUS;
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
            Cover.ofModel(11.0d, 25.0d, 11.0d, 37.0d),   // the roof of the cab
            Cover.ofModel(24.0d, 29.0d, 11.0d, 23.0d),   // the nose in front of it
            Cover.ofModel(-29.0d, 11.0d, 8.0d, 37.0d));   // the hood over the engine

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    // there is a lamp on the ceiling of its cab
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
        return 50.0d * KMH;
    }

    // ---- sounds (played on the client: see EngineSounds and HornSounds) ---------------------

    @Override
    public boolean hasEngineSound() {
        return true;
    }

    // its own engine: the recordings of a diesel railcar, revving while it pulls and winding
    // down while it brakes
    @Override
    public EngineSet getEngineSet() {
        return EngineSet.SUIGUN;
    }

    // While it is switched on the engine idles. That is the engine itself, so it is louder
    // than the electric locomotive's buzz, and it drops back while the engine is heard working.
    @Override
    public String getIdleSound() {
        return "engine/diesel_idle";
    }

    @Override
    public float getIdleVolume() {
        return 0.45f;
    }

    @Override
    public float getIdleUnderEngine() {
        return 0.3f;
    }

    // its horn is a five-note air horn
    @Override
    public SoundEvent getHornSound() {
        return AshenRail.DIESEL_HORN_SOUND.get();
    }

    @Override
    public void dropCarItem() {
        ItemStack stackToDrop = new ItemStack(DIESEL_LOCOMOTIVE_ITEMS.get(this.getColor()).get());
        this.spawnAtLocation(stackToDrop);
    }

    // ---- exhaust and fans (client only) -----------------------------------------------------

    // Under power a little exhaust comes out of the roof (see SteamPuffParticle): one small
    // puff every so many ticks, leaving at this speed in blocks per tick. It is gone within a
    // second - far less than the steam locomotive's smoke.
    private static final int EXHAUST_EVERY = 2;
    private static final double EXHAUST_SPEED = 0.16d;

    // How fast the fans on the roof turn, in radians per tick: while the engine idles, and
    // while it pulls. They take a couple of seconds to change speed, and to run down.
    private static final float FAN_IDLE = 0.35f;
    private static final float FAN_WORKING = 0.9f;
    private static final float FAN_EASE = 0.04f;

    private float fanSpeed = 0.0f;
    private float fanTurn = 0.0f;
    private float prevFanTurn = 0.0f;

    // how far the fans have turned, in radians
    public float getFanTurn(float partialTicks) {
        return Mth.lerp(partialTicks, this.prevFanTurn, this.fanTurn);
    }

    private void emitExhaust() {
        double yawRad = Math.toRadians(this.getYRot());
        double ahead = DieselLocomotiveParts.EXHAUST_OFFSET;

        // (a spot this far ahead of the middle, turned the way the locomotive points)
        this.level().addParticle(
                AshenRail.DIESEL_EXHAUST.get(),
                this.getX() - ahead * Math.sin(yawRad) + (this.random.nextDouble() - 0.5d) * 0.06d,
                this.getY() + DieselLocomotiveParts.EXHAUST_HEIGHT,
                this.getZ() + ahead * Math.cos(yawRad) + (this.random.nextDouble() - 0.5d) * 0.06d,
                (this.random.nextDouble() - 0.5d) * 0.03d,
                EXHAUST_SPEED,
                (this.random.nextDouble() - 0.5d) * 0.03d
        );
    }

    @Override
    public void tick() {
        // (before the car looks whether it has what it needs: see hasPowerSupply)
        if (!this.level().isClientSide) this.useOil();

        super.tick();

        if (!this.level().isClientSide && this.isPowered() && !this.isSupplied()) {
            // the oil has run out
            this.switchPower(false);
            for (Entity rider : this.getPassengers()) {
                if (rider instanceof Player player && this.isDriver(rider)) player.displayClientMessage(this.getNoPowerMessage(), true);
            }
        }

        if (this.level().isClientSide) {
            boolean pulling = this.entityData.get(THROTTLE) > 0;
            if (pulling && this.tickCount % EXHAUST_EVERY == 0) emitExhaust();

            float wanted = !this.isPowered() ? 0.0f : (pulling ? FAN_WORKING : FAN_IDLE);
            this.fanSpeed += (wanted - this.fanSpeed) * FAN_EASE;
            if (wanted == 0.0f && this.fanSpeed < 0.002f) this.fanSpeed = 0.0f;

            this.prevFanTurn = this.fanTurn;
            this.fanTurn += this.fanSpeed;
            if (this.fanTurn > Mth.TWO_PI) {
                this.fanTurn -= Mth.TWO_PI;
                this.prevFanTurn -= Mth.TWO_PI;
            }
        }
    }
}
