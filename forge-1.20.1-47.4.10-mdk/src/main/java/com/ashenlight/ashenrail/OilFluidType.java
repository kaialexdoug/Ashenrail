package com.ashenlight.ashenrail;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.fluids.FluidType;

import java.util.function.Consumer;

// Oil, as a kind of liquid: black, a little thicker than water, and far from as thick as lava. It is
// harder to move through than water is. (How fast it spreads is set where it is registered, in
// AshenRail; what it looks like is in OilLook, and what it does to people in OilBlock.)
public class OilFluidType extends FluidType {
    // How much of their speed someone in it keeps each tick, and the same while they sprint. (In
    // water it is 0.8 and 0.9, in lava 0.5.)
    private static final double KEPT = 0.7d, KEPT_SPRINTING = 0.8d;
    // ... and of their speed up or down (0.8 in water)
    private static final double KEPT_UPRIGHT = 0.75d;

    public OilFluidType() {
        super(Properties.create()
                .density(900).viscosity(2000)
                .motionScale(0.01d)
                .fallDistanceModifier(0.0f)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY));
    }

    // (the same as moving in water, with the numbers above)
    @Override
    public boolean move(FluidState state, LivingEntity entity, Vec3 wanted, double gravity) {
        double height = entity.getY();
        boolean sinking = entity.getDeltaMovement().y <= 0.0d;
        double kept = entity.isSprinting() ? KEPT_SPRINTING : KEPT;

        entity.moveRelative(0.02f * (float) entity.getAttributeValue(ForgeMod.SWIM_SPEED.get()), wanted);
        entity.move(MoverType.SELF, entity.getDeltaMovement());

        Vec3 slowed = entity.getDeltaMovement().multiply(kept, KEPT_UPRIGHT, kept);
        Vec3 moved = entity.getFluidFallingAdjustedMovement(gravity, sinking, slowed);
        // out of it at its edge
        boolean climbs = entity.horizontalCollision && entity.isFree(moved.x, moved.y + 0.6d - entity.getY() + height, moved.z);
        entity.setDeltaMovement(climbs ? new Vec3(moved.x, 0.3d, moved.z) : moved);
        return true;
    }

    @Override
    public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
        consumer.accept(new OilLook());
    }
}
