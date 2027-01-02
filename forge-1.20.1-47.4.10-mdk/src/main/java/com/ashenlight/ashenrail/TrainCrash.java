package com.ashenlight.ashenrail;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Trains coming off the track. Server only.
//
// Three things derail a train. Running into another car faster than couplers can take
// (TrainCar.COUPLING_SPEED_LIMIT): every car of the train that ran into it derails, and so
// does the car it struck - with the whole of that car's train, if that train was coming to
// meet it. And running off the end of the line: the car that ran off it derails - and the
// rest of its train with it, if the train was going faster than that limit. Slower, and the rest
// rolls on, up against the one that derailed or off the end after it. What has run off the line
// does not stop there: it goes on as fast as it was going, until it comes to rest (see CarSlide).
// And taking a curve too fast (see CurveDerail): the cars that are too fast for it fall over
// outward and slide off the track on their sides; the rest of the train stays on it, derailed.
//
// What derailing does to a car is in TrainCar (see "derailing" there). This is the crash
// itself: the bang, the smoke that bursts out of every car that derails, and what it does to
// whoever is in those cars or near them.
public final class TrainCrash {

    private TrainCrash() {}

    // ---- who is hurt --------------------------------------------------------------------------
    //
    // Whoever is in a car that derails, or right up against it, is hurt the most. Further off
    // it is less, evenly, down to nothing at DAMAGE_REACH blocks from the car.
    //
    // (In half hearts; speeds are in blocks per tick.)

    public static final double DAMAGE_REACH = 3.0d;

    // the most, in a crash at the slowest speed that is one (the coupling speed limit) ...
    public static final float DAMAGE_AT_LIMIT = 8.0f;
    // ... and this much more for each block per tick faster, up to MOST_DAMAGE. (At a train's
    // top speed: 17. Two trains meeting head on at speed: 18.)
    public static final float DAMAGE_PER_SPEED = 30.0f;
    public static final float MOST_DAMAGE = 18.0f;
    // A car that rolls off the end of the line slower than the limit does that much less:
    // half the speed, half the harm.

    private static float mostDamage(double speed) {
        double limit = TrainCar.COUPLING_SPEED_LIMIT;
        if (speed < limit) return (float) (DAMAGE_AT_LIMIT * speed / limit);
        return (float) Math.min(MOST_DAMAGE, DAMAGE_AT_LIMIT + (speed - limit) * DAMAGE_PER_SPEED);
    }

    // ---- what the game calls the harm -----------------------------------------------------------
    //
    // (data/ashenrail/damage_type: these are what the death messages go by)

    // struck by a moving car (see CarCollision)
    public static final ResourceKey<DamageType> RUN_OVER = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(AshenRail.MODID, "run_over"));
    // in or near a car that derailed
    public static final ResourceKey<DamageType> TRAIN_CRASH = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(AshenRail.MODID, "train_crash"));

    // `by`: the car that did it, or null
    public static DamageSource source(Level level, ResourceKey<DamageType> type, Entity by) {
        return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(type)
                .map(holder -> by == null ? new DamageSource(holder) : new DamageSource(holder, by))
                // (a world whose data has lost them: the harm is done all the same)
                .orElseGet(() -> level.damageSources().generic());
    }

    // ---- the ways a train derails -----------------------------------------------------------

    // a train going slower than this, in blocks per tick, is standing
    private static final double STANDING = 1.0e-3d;

    // The cars of `train` have run into another car, `leading` first, too fast for their
    // couplers. `met`: which car, and how fast (see TrainCar.clampToCars).
    public static void collide(List<TrainCar> train, TrainCar leading, TrainCar.Room met) {
        TrainCar struck = met.blocker();
        double speed = met.closing();

        // The train that ran into it derails, and the car it struck. A train that stood
        // there, or was run into from behind, loses no more than that one car - but one that
        // was itself coming the other way has run into this one just as much, and derails
        // whole as well.
        List<TrainCar> cars = new ArrayList<>(train);
        if (met.oncoming() > STANDING && !struck.isAlone()) {
            for (TrainCar car : struck.getAssembly().getCars()) {
                if (!cars.contains(car)) cars.add(car);
            }
        }
        if (!cars.contains(struck)) cars.add(struck);

        // (where the two met: at the faces of their couplers)
        Vec3 where = leading.position().lerp(struck.position(), leading.getCouplerReach() / TrainCar.getSpacingBetweenCars(leading, struck));
        wreck(cars, cars, where, speed);
    }

    // `cars`, which are all in one train, have run off the end of the line at `speed` blocks per
    // tick (positive = toward the front of the train), `first` at the head of them. `left`: how
    // much of this tick's step there was no track for.
    public static void runOff(List<TrainCar> cars, TrainCar first, double speed, double left) {
        List<TrainCar> off = new ArrayList<>(cars);
        // (which way round each is, while it is still in the train)
        double[] facing = off.stream().mapToDouble(TrainCar::getTrainFacing).toArray();

        wreck(off, off, first.position(), Math.abs(speed));

        // (all of them leave the track before any of them moves: they go together)
        for (int i = 0; i < facing.length; i++) off.get(i).leaveTrack(speed * facing[i]);
        for (int i = 0; i < facing.length; i++) off.get(i).finishStep(left * facing[i]);
    }

    // a car that stood or ran on its track was run into at `speed` by one that has left it (see
    // CarSlide): it derails as well, and goes on as it was going
    public static void struckByWreck(TrainCar car, double speed) {
        double own = car.groundSpeed().dot(CarCollision.forward(car));
        wreck(List.of(car), List.of(car), car.position(), speed);
        car.leaveTrack(own);
    }

    // `over`, some of the cars of `train`, have gone over in a curve that the train took too fast, at
    // `speed` blocks per tick (positive = toward the front of the train). They fall to the outside of it
    // and slide on; the others stay where they are. Whoever is not in or near a car that falls is not
    // hurt.
    public static void tipOver(List<TrainCar> train, List<TrainCar> over, double speed) {
        // (which way round each is, and where the outside of its curve, while it is still on it)
        double[] facing = over.stream().mapToDouble(TrainCar::getTrainFacing).toArray();
        int[] side = over.stream().mapToInt(CurveDerail::outside).toArray();

        wreck(train, over, over.get(0).position(), Math.abs(speed));

        for (TrainCar car : train) car.standFast();
        for (int i = 0; i < facing.length; i++) {
            over.get(i).leaveTrack(speed * facing[i]);
            over.get(i).tipOver(side[i]);
        }
    }

    // `harmful`: those of the cars that hurt whoever is in them or near them
    private static void wreck(List<TrainCar> cars, List<TrainCar> harmful, Vec3 where, double speed) {
        // (a car that is off the track already cannot come off it again)
        List<TrainCar> wrecked = new ArrayList<>();
        // (who was in which car: it throws them out)
        Map<Entity, TrainCar> riders = new HashMap<>();
        for (TrainCar car : cars) {
            if (car.isDerailed() || car.isRemoved()) continue;
            for (Entity rider : car.getPassengers()) riders.put(rider, car);
            car.derail();
            wrecked.add(car);
        }
        if (wrecked.isEmpty() || !(wrecked.get(0).level() instanceof ServerLevel level)) return;

        // the bang: an explosion's, heard as far off as one
        RandomSource random = level.random;
        level.playSound(null, where.x, where.y + 1.0d, where.z, SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL,
                4.0f, (1.0f + (random.nextFloat() - random.nextFloat()) * 0.2f) * 0.7f);

        for (TrainCar car : wrecked) burst(level, car);

        wrecked.retainAll(harmful);
        if (wrecked.isEmpty()) return;
        AABB around = null;
        for (TrainCar car : wrecked) {
            around = around == null ? car.getBoundingBox() : around.minmax(car.getBoundingBox());
        }

        // everyone is hurt once, by the car they are nearest to
        float most = mostDamage(speed);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, around.inflate(DAMAGE_REACH + 1.0d))) {
            if (!living.isAlive() || living.isSpectator()) continue;

            double nearest = DAMAGE_REACH;
            for (TrainCar car : wrecked) {
                nearest = Math.min(nearest, riders.get(living) == car ? 0.0d : CarCollision.distance(car, living));
            }

            float damage = (float) (most * (1.0d - nearest / DAMAGE_REACH));
            if (damage > 0.0f) living.hurt(source(level, TRAIN_CRASH, null), damage);
        }
    }

    // ---- the smoke --------------------------------------------------------------------------------

    // how many puffs burst out of each half block of a car's length
    private static final int BURST_PUFFS = 7;

    // smoke out of the whole of a car, from end to end and from floor to roof
    private static void burst(ServerLevel level, TrainCar car) {
        Vec3 forward = CarCollision.forward(car);
        double length = car.getCarLength();
        double height = car.getCarHeight();

        for (double along = -length / 2.0d + 0.25d; along < length / 2.0d; along += 0.5d) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE,
                    car.getX() + forward.x * along, car.getY() + height * 0.55d, car.getZ() + forward.z * along,
                    BURST_PUFFS, 0.3d, height * 0.22d, 0.3d, 0.02d);
        }
    }
}
