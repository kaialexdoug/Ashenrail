package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.AshenRail;
import com.ashenlight.ashenrail.SteamLocomotiveModel;
import com.ashenlight.ashenrail.SteamLocomotiveParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.STEAM_LOCOMOTIVE_ITEMS;

public class SteamLocomotive extends TrainCar {
    public SteamLocomotive(EntityType<?> type, Level level) {
        super(type, level);
    }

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

    // there is a lamp on the ceiling of its cab
    @Override
    public boolean hasInteriorLights() {
        return true;
    }

    @Override
    public boolean isLocomotive() {
        return true;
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

    @Override
    public void tick() {
        super.tick();

        // (the smoke is not made here: it comes with the huffs, from SteamChuff)
        if (this.level().isClientSide) {
            if (this.isHornOn()) emitSteam(STEAM_SPEED);
        }
    }
}
