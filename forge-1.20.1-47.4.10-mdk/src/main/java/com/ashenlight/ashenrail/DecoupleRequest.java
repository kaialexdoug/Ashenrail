package com.ashenlight.ashenrail;

// Sent by a rider's game to the server when they press one of the two buttons for decoupling in the
// train menu: to let go of the car at the nose of the one they are riding, or at its tail. (In the
// menu they are in front and at the back as the rider looks: see DecoupleButton.)
public class DecoupleRequest {
    public final boolean nose;

    public DecoupleRequest(boolean nose) {
        this.nose = nose;
    }
}
