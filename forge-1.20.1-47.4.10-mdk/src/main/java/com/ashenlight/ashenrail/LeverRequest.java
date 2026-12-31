package com.ashenlight.ashenrail;

// Sent by a driver's game to the server when they move the driving lever:
// how many steps, up (toward power) if positive and down (toward brake) if negative.
public class LeverRequest {
    public final int steps;

    public LeverRequest(int steps) {
        this.steps = steps;
    }
}
