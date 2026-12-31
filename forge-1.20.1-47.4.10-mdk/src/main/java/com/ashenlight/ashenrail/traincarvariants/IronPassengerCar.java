package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.IronPassengerCarParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.IRON_PASSENGER_CAR_ITEMS;

// An iron passenger car: one long room on two bogies, with four windows down each side, a door
// in each end, four seats and a lamp over each. It has no engine: a locomotive pulls it.
public class IronPassengerCar extends TrainCar {
    public IronPassengerCar(EntityType<?> type, Level level) {
        super(type, level);
    }

    // the foot of its walls and the cushions of its seats are painted. red is the colour its
    // plain names belong to.
    @Override
    public DyeColor getPlainColor() {
        return DyeColor.RED;
    }

    @Override
    public String getTextureId() {
        return coloredId("iron_passenger_car", this.getColor(), this.getPlainColor());
    }

    @Override
    public String getModelId() {
        return "iron_passenger_car";
    }

    // four seats, one behind the other, all facing the front of the car. a passenger takes
    // the one nearest to where they clicked on the car.
    @Override
    public int getSeatCount() {
        return IronPassengerCarParts.SEAT_OFFSETS.length;
    }

    @Override
    public Vec3 getSeatOffset(int seat) {
        return new Vec3(0.0d, IronPassengerCarParts.SEAT_HEIGHT, IronPassengerCarParts.SEAT_OFFSETS[seat]);
    }

    @Override
    public Vec3 getSeatOffset() {
        return getSeatOffset(0);
    }

    // it rides on two bogies that follow the track by themselves
    @Override
    public double getBogieOffset() {
        return IronPassengerCarParts.BOGIE_OFFSET;
    }

    @Override
    public double[] getAxleOffsets() {
        return IronPassengerCarParts.AXLE_OFFSETS;
    }

    @Override
    public double getWheelRadius() {
        return IronPassengerCarParts.WHEEL_RADIUS;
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

    // its ceiling lamps: any passenger can switch them, with the power key or in the train menu
    @Override
    public boolean hasInteriorLights() {
        return true;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }

    @Override
    public void dropCarItem() {
        ItemStack stackToDrop = new ItemStack(IRON_PASSENGER_CAR_ITEMS.get(this.getColor()).get());
        this.spawnAtLocation(stackToDrop);
    }
}
