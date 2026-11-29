package com.smartinventory.identity.security;

import com.smartinventory.config.AppProperties;
import org.springframework.core.env.Environment;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

public final class JwtSecrets {

    private JwtSecrets() {
    }

    public static String resolve(Environment environment, AppProperties properties) {
        if (environment.containsProperty("app.jwt.secret")) {
            String dotted = environment.getProperty("app.jwt.secret");
            return dotted == null ? "" : dotted;
        }
        String bound = properties.getJwtSecret();
        return bound == null ? "" : bound;
    }

    public static SecretKey parse(String configured) {
        if (configured == null || configured.isBlank()) {
            throw new IllegalStateException("APP_JWT_SECRET must be Base64-encoded and decode to at least 32 bytes.");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(configured.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("APP_JWT_SECRET must be Base64-encoded and decode to at least 32 bytes.");
        }
        if (decoded.length < 32) {
            throw new IllegalStateException("APP_JWT_SECRET must be Base64-encoded and decode to at least 32 bytes.");
        }
        return new SecretKeySpec(decoded, "HmacSHA256");
    }
}
