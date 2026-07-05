package com.aislate.learning.application.fake;

import java.time.Instant;

import com.aislate.learning.application.port.out.ClockPort;

/** Deterministic clock for application-layer tests. */
public class FixedClock implements ClockPort {

    private Instant now;

    public FixedClock(Instant now) {
        this.now = now;
    }

    @Override
    public Instant now() {
        return now;
    }

    public void advanceTo(Instant instant) {
        this.now = instant;
    }
}
