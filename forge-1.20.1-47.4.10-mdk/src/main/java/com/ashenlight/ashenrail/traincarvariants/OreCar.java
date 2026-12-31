package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.OreCarModel;
import com.ashenlight.ashenrail.OreCarParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import static com.ashenlight.ashenrail.AshenRail.ORE_CAR_ITEMS;

public class OreCar extends TrainCar {
    public OreCar(EntityType<?> type, Level level) {
        super(type, level);
    }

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

    @Override
    public Vec3 getSeatOffset() {
        // On the floor of the tub (which is 11 pixels up), a little behind the middle of the
        // car: a sitting rider's legs reach forward, so this puts the whole of them in the
        // middle.
        return new Vec3(0.0d, 0.15d, -0.3d);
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

    @Override
    public void dropCarItem() {
        ItemStack stackToDrop = new ItemStack(ORE_CAR_ITEMS.get(this.getColor()).get());
        this.spawnAtLocation(stackToDrop);
    }

    @Override
    public void tick() {
        super.tick();
    }
}
