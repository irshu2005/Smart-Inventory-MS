package com.smartinventory.support;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class TestSecrets {

    private TestSecrets() {
    }

    public static String jwt() {
        return Base64.getEncoder().encodeToString("test-only-jwt-signing-key-32byte".getBytes(StandardCharsets.US_ASCII));
    }
}
