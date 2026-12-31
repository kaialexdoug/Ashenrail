package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.AshenRail;
import com.ashenlight.ashenrail.DieselLocomotiveParts;
import com.ashenlight.ashenrail.EngineSet;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.DIESEL_LOCOMOTIVE_ITEMS;

// A diesel locomotive: a cab at the front, the engine under a long hood behind it, and two
// bogies. Its engine idles while it is switched on and revs while it pulls, its fans turn, and
// a little exhaust comes out of its roof under power.
public class DieselLocomotive extends TrainCar {
    public DieselLocomotive(EntityType<?> type, Level level) {
        super(type, level);
    }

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
        super.tick();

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
