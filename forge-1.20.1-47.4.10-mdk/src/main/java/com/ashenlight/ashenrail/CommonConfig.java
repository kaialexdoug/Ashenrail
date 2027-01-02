package com.ashenlight.ashenrail;

import net.minecraftforge.common.ForgeConfigSpec;

// The settings that are the same for everyone in a world: on a server, the server's own count. Forge keeps
// them in config/ashenrail-common.toml.
public final class CommonConfig {

    private CommonConfig() {}

    public static final int MOST_TRAIN_CARS = 100;

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    static {
        BUILDER.push("assembler");
    }

    public static final ForgeConfigSpec.IntValue MAX_TRAIN_CARS = BUILDER
            .comment("How many cars a train can have at most for the train assembler to add another one.",
                    "(Cars that are coupled to the train some other way count as well, but can always be coupled.)")
            .defineInRange("maxTrainCars", 30, 1, MOST_TRAIN_CARS);

    static {
        BUILDER.pop();
        BUILDER.push("derailing");
    }

    public static final int MOST_CURVE_SPEED = 200;

    public static final ForgeConfigSpec.IntValue CURVE_SPEED = BUILDER
            .comment("The fastest a train can go round a curve with a radius of 10 blocks without derailing, in km/h.",
                    "The tighter a curve, the slower it has to be taken: with 40, a curve of 5 blocks can be taken at 28 km/h,",
                    "one of 10 blocks at 40 km/h, and one of 20 blocks at 57 km/h. 0: trains never derail in curves.")
            .defineInRange("curveSpeed", 40, 0, MOST_CURVE_SPEED);

    static {
        BUILDER.pop();
    }

    static final ForgeConfigSpec SPEC = BUILDER.build();
}
