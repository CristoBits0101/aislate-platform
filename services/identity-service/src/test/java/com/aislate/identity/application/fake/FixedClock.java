package com.aislate.identity.application.fake;

import java.time.Instant;

import com.aislate.identity.application.port.out.ClockPort;

/** Deterministic clock fake. */
public class FixedClock implements ClockPort {

    private Instant now;

    public FixedClock(Instant now) {
        this.now = now;
    }

    @Override
    public Instant now() {
        return now;
    }

    public void advanceSeconds(long seconds) {
        now = now.plusSeconds(seconds);
    }
}
