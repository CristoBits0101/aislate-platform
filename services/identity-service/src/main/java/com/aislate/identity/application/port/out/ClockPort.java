package com.aislate.identity.application.port.out;

import java.time.Instant;

/** Outbound port abstracting the system clock, keeps use cases testable. */
public interface ClockPort {

    Instant now();
}
