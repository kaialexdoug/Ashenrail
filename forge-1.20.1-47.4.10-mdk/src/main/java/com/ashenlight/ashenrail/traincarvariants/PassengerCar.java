package com.ashenlight.ashenrail.traincarvariants;

import com.ashenlight.ashenrail.IronPassengerCarParts;
import com.ashenlight.ashenrail.TrainCar;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

// What the iron passenger car and the wooden ones have in common: one long room on two bogies, with four
// windows down each side, a door in each end, and four seats. It has no engine: a locomotive pulls it.
//
// (Both models are made by model_tools/PassengerCarBuilder.java, with the same seats and wheels: the numbers
// in IronPassengerCarParts are those of the wooden cars too.)
public abstract class PassengerCar extends TrainCar {
    protected PassengerCar(EntityType<?> type, Level level) {
        super(type, level);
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

    // its ceiling lamps: any passenger can switch them, with the power key or in the train menu
    @Override
    public boolean hasInteriorLights() {
        return true;
    }

    @Override
    public boolean isLocomotive() {
        return false;
    }
}
