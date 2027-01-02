package com.ashenlight.ashenrail;

import net.minecraft.world.inventory.DataSlot;

// How the schedule of a train stands, and whether there is anything in it: the server tells it to whoever has
// a locomotive's menu open (see SchedulePanel).
final class ScheduleState extends DataSlot {
    private static final int EMPTY = 4;

    private final TrainCar car;
    private int told = EMPTY;

    ScheduleState(TrainCar car) {
        this.car = car;
    }

    @Override
    public int get() {
        if (this.car == null || !this.car.isLocomotive() || this.car.level().isClientSide) return this.told;
        Autopilot pilot = Autopilot.of(this.car);
        return pilot.state().ordinal() | (pilot.schedule().isEmpty() ? EMPTY : 0);
    }

    @Override
    public void set(int value) {
        this.told = value;
    }

    Autopilot.State state() {
        return Autopilot.State.values()[this.get() % EMPTY];
    }

    boolean isEmpty() {
        return this.get() >= EMPTY;
    }
}
