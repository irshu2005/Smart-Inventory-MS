package com.smartinventory.config;

import com.smartinventory.identity.security.JwtSecrets;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class StartupGuards {

    public StartupGuards(Environment environment, AppProperties properties) {
        require("SPRING_DATASOURCE_URL", environment.getProperty("spring.datasource.url"));
        require("SPRING_DATASOURCE_USERNAME", environment.getProperty("spring.datasource.username"));
        require("SPRING_DATASOURCE_PASSWORD", environment.getProperty("spring.datasource.password"));
        properties.allowedOrigins();
        String jwtSecret = JwtSecrets.resolve(environment, properties);
        properties.setJwtSecret(jwtSecret);
        JwtSecrets.parse(jwtSecret);
        requireBootstrapPair(properties.getBootstrapAdminUsername(), properties.getBootstrapAdminPassword());
    }

    private static void requireBootstrapPair(String username, String password) {
        boolean hasUsername = username != null && !username.isBlank();
        boolean hasPassword = password != null && !password.isBlank();
        if (hasUsername != hasPassword) {
            throw new IllegalStateException("APP_BOOTSTRAP_ADMIN_USERNAME and APP_BOOTSTRAP_ADMIN_PASSWORD must both be set.");
        }
    }

    private static void require(String name, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required.");
        }
    }
}
