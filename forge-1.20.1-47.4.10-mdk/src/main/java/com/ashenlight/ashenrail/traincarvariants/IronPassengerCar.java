package com.ashenlight.ashenrail.traincarvariants;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

import static com.ashenlight.ashenrail.AshenRail.IRON_PASSENGER_CAR_ITEMS;

// The iron passenger car, in every colour: a smooth floor, a roof that is flush with its walls, and two
// strips of light along its ceiling.
public class IronPassengerCar extends PassengerCar {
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

    // what the rain falls on (see the covers in TrainCar)
    private static final List<Cover> COVERS = List.of(
            Cover.ofModel(-30.0d, 30.0d, 11.0d, 38.0d));   // the roof, which is flush with the walls

    @Override
    public List<Cover> getCovers() {
        return COVERS;
    }

    @Override
    public void dropCarItem() {
        this.spawnAtLocation(new ItemStack(IRON_PASSENGER_CAR_ITEMS.get(this.getColor()).get()));
    }
}
