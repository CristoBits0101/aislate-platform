package com.aislate.learning.application.port.out;

import java.time.Instant;

/** Outbound port: source of the current time, fakeable in tests. */
@FunctionalInterface
public interface ClockPort {

    Instant now();
}
