package com.ashenlight.ashenrail;

import net.minecraftforge.common.ForgeConfigSpec;

// Each player's own sound, spark and speed readout settings. Forge keeps them in config/ashenrail-client.toml and reads
// the file again whenever it is saved, so they can be changed while the game is running.
public final class ClientConfig {

    private ClientConfig() {}

    // what the speed beside the driving lever is measured in. A block is a metre.
    public enum SpeedUnit {
        METERS_PER_SECOND("m/s", 1.0d),
        YARDS_PER_SECOND("yd/s", 1.0936133d),
        KILOMETERS_PER_HOUR("km/h", 3.6d),
        MILES_PER_HOUR("mph", 2.2369363d);

        public final String label;
        // how many of this unit one metre per second is
        public final double perMeterPerSecond;

        SpeedUnit(String label, double perMeterPerSecond) {
            this.label = label;
            this.perMeterPerSecond = perMeterPerSecond;
        }
    }

    // what the distance to a train assembler ahead is measured in
    public enum DistanceUnit {
        METERS("meters", 1.0d),
        YARDS("yards", 1.0936133d);

        public final String id;
        // how many of this unit one metre is
        public final double perMeter;

        DistanceUnit(String id, double perMeter) {
            this.id = id;
            this.perMeter = perMeter;
        }
    }

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    static {
        BUILDER.push("engine");
    }

    public static final ForgeConfigSpec.IntValue ENGINE_VOLUME = BUILDER
            .comment("How loud the locomotives' engines are: the electric one's motors and buzz, the diesel's engine,",
                    "and the steam locomotive's huffing. In percent: 100 is normal, 0 turns them off.")
            .defineInRange("engineVolume", 100, 0, 200);

    static {
        BUILDER.pop();
        BUILDER.push("screech");
    }

    public static final ForgeConfigSpec.DoubleValue DULL_RADIUS = BUILDER
            .comment("The dull screech. A car going 29 km/h or faster starts it on curves tighter than this",
                    "radius, in blocks. A slower car needs a tighter curve: at a crawl, one of less than",
                    "half this radius. The tighter the curve and the faster the car, the louder it is.",
                    "Bigger: gentler curves screech too. 0: never.")
            .defineInRange("dullRadius", 16.0, 0.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue SHARP_RADIUS = BUILDER
            .comment("The sharp, high screech, which joins the dull one on very tight curves. It works",
                    "the same way: this is the radius, in blocks, it starts at for a car going 29 km/h or faster.",
                    "0: never on curves. (It is also the sound of braking as hard as the brakes go.)")
            .defineInRange("sharpRadius", 8.0, 0.0, 64.0);

    public static final ForgeConfigSpec.DoubleValue SCREECH_MIN_SPEED = BUILDER
            .comment("Cars slower than this never screech, in blocks per second.",
                    "(Top speed is 8 blocks per second.)")
            .defineInRange("screechMinSpeed", 1.0, 0.0, 8.0);

    public static final ForgeConfigSpec.IntValue SCREECH_VOLUME = BUILDER
            .comment("How loud the screeches are, in percent. 100 is normal, 0 turns them off.")
            .defineInRange("screechVolume", 100, 0, 200);

    static {
        BUILDER.pop();
        BUILDER.push("sparks");
    }

    public static final ForgeConfigSpec.DoubleValue SPARK_RADIUS = BUILDER
            .comment("Wheels throw sparks on curves tighter than this radius, in blocks.",
                    "Bigger: gentler curves spark too. 0: never on curves.",
                    "(Sparks from braking as hard as the brakes go do not depend on this.)")
            .defineInRange("sparkRadius", 9.0, 0.0, 64.0);

    public static final ForgeConfigSpec.IntValue SPARK_AMOUNT = BUILDER
            .comment("How many sparks there are, in percent. 100 is normal, 0 turns them off.")
            .defineInRange("sparkAmount", 100, 0, 200);

    static {
        BUILDER.pop();
        BUILDER.push("hud");
    }

    public static final ForgeConfigSpec.EnumValue<SpeedUnit> SPEED_UNIT = BUILDER
            .comment("What the speed beside the driving lever is measured in.")
            .defineEnum("speedUnit", SpeedUnit.METERS_PER_SECOND);

    public static final ForgeConfigSpec.EnumValue<DistanceUnit> DISTANCE_UNIT = BUILDER
            .comment("What the distance to a train assembler ahead is measured in, while driving.")
            .defineEnum("distanceUnit", DistanceUnit.METERS);

    static {
        BUILDER.pop();
    }

    static final ForgeConfigSpec SPEC = BUILDER.build();
}
