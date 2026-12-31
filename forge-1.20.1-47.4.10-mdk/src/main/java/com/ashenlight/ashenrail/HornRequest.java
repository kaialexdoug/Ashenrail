package com.ashenlight.ashenrail;

// Sent by a rider's game to the server when they press the horn key on a locomotive (on) and
// when they let go of it again (off).
public class HornRequest {
    public final boolean on;

    public HornRequest(boolean on) {
        this.on = on;
    }
}
