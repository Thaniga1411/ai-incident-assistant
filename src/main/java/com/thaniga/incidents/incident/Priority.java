package com.thaniga.incidents.incident;

import java.time.Duration;

/** P1 is the most urgent. Each priority has a target time to fix, counted from when the incident was reported. */
public enum Priority {
    P1(4), P2(8), P3(24), P4(72);

    public final Duration target;

    Priority(int hours) {
        this.target = Duration.ofHours(hours);
    }
}
