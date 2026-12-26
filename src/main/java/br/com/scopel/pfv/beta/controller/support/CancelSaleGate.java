package br.com.scopel.pfv.beta.controller.support;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

public final class CancelSaleGate {

    static final long QUIET_NANOS = 2_000_000_000L;

    private final LongSupplier clock;
    private long lastActivityAt;
    private boolean asking;

    public CancelSaleGate() {
        this(System::nanoTime);
    }

    CancelSaleGate(LongSupplier clock) {
        this.clock = clock;
        this.lastActivityAt = clock.getAsLong() - QUIET_NANOS;
    }

    public boolean approve(BooleanSupplier confirmation) {
        if (asking) {
            return false;
        }
        long now = clock.getAsLong();
        boolean repeated = now - lastActivityAt < QUIET_NANOS;
        lastActivityAt = now;
        if (repeated) {
            return false;
        }
        asking = true;
        try {
            return confirmation.getAsBoolean();
        } finally {
            asking = false;
            lastActivityAt = clock.getAsLong();
        }
    }
}
