package com.ashenlight.ashenrail;

// Sent by a driver's game to the server when they set the speed limit of their train, in km/h (see
// SpeedLimitSlider).
public record SpeedLimitRequest(int kmh) {}
