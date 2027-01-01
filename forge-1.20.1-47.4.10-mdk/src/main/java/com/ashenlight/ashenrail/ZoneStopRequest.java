package com.ashenlight.ashenrail;

// Sent by a driver's game to the server when they press or let go of the key that stops the train on the
// plates of a train assembler (see ZoneStop).
public record ZoneStopRequest(boolean held) {}
