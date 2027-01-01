package com.ashenlight.ashenrail;

import net.minecraft.network.chat.Component;

// A car that carries a lot of one thing: an ore car, a tank car. Whoever looks at it is told how
// much is in it, out of how much there can be, and of what (see CargoHud).
public interface Cargo {
    int getCargoAmount();

    int getCargoRoom();

    // what it is, or null when there is nothing in it
    Component getCargoName();
}
