package com.ashenlight.ashenrail;

// Sent by a driver's game to the server when they press or let go of a steering key: which
// way their train is to go where the track divides. -1 left, 0 straight on, 1 right.
public class SteerRequest {
    public final int steer;

    public SteerRequest(int steer) {
        this.steer = steer;
    }
}
