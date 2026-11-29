package com.smartinventory.identity.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Argon2GateTest {

    @Test
    void zeroPermitsRejectImmediately() {
        Argon2Gate gate = new Argon2Gate(0, java.time.Duration.ofMillis(50));
        assertThat(gate.tryEnter()).isFalse();
        assertThat(gate.availablePermits()).isZero();
    }

    @Test
    void aHeldPermitRejectsTheNextCallerUntilItIsReleased() {
        Argon2Gate gate = new Argon2Gate(1, java.time.Duration.ofMillis(20));
        assertThat(gate.tryEnter()).isTrue();
        assertThat(gate.tryEnter()).isFalse();
        gate.exit();
        assertThat(gate.tryEnter()).isTrue();
        gate.exit();
    }
}
