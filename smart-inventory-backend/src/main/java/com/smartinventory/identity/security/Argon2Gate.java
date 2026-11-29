package com.smartinventory.identity.security;

import java.time.Duration;
import java.util.concurrent.Semaphore;

/**
 * Caps concurrent Argon2id work. Each permit can retain about 128 MiB on the JVM heap.
 * When every permit is in use, callers wait up to the configured timeout and are then rejected.
 */
public final class Argon2Gate {

    private final Semaphore permits;
    private final Duration timeout;

    public Argon2Gate(int maxConcurrent, Duration timeout) {
        if (maxConcurrent < 0) {
            throw new IllegalArgumentException("Argon2 concurrency must be zero or greater.");
        }
        this.permits = new Semaphore(maxConcurrent, true);
        this.timeout = timeout == null ? Duration.ZERO : timeout;
    }

    public boolean tryEnter() {
        try {
            return permits.tryAcquire(Math.max(0, timeout.toMillis()), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void exit() {
        permits.release();
    }

    public int availablePermits() {
        return permits.availablePermits();
    }
}
