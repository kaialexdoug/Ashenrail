package com.ashenlight.ashenrail;

import java.util.Locale;

// How the light switch of a car is set (see "the lights inside" in TrainCar): off, on, or auto,
// which leaves the lamps to the daylight - lit while it is dark round the car, out while it is
// light. (Cars are saved with the number of their setting: new ones go at the end.)
public enum LightMode {
    OFF,
    ON,
    AUTO;

    private static final LightMode[] ALL = values();

    public static LightMode byId(int id) {
        return id >= 0 && id < ALL.length ? ALL[id] : OFF;
    }

    public byte id() {
        return (byte) this.ordinal();
    }

    // the name of the setting on its button in the train menu
    public String translationKey() {
        return "gui.ashenrail.train_menu.lights." + this.name().toLowerCase(Locale.ROOT);
    }
}
