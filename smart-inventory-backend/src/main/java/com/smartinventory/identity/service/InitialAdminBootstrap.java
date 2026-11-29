package com.smartinventory.identity.service;

import com.smartinventory.config.AppProperties;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.Role;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class InitialAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdminBootstrap.class);

    private final AppProperties properties;
    private final AppUserRepository users;
    private final Argon2PasswordEncoder passwordEncoder;
    private final Argon2Gate argon2Gate;

    public InitialAdminBootstrap(
            AppProperties properties,
            AppUserRepository users,
            Argon2PasswordEncoder passwordEncoder,
            Argon2Gate argon2Gate
    ) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.argon2Gate = argon2Gate;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = blankToNull(properties.getBootstrapAdminUsername());
        String password = blankToNull(properties.getBootstrapAdminPassword());
        if (username == null && password == null) {
            return;
        }
        if (username == null || password == null) {
            throw new IllegalStateException("APP_BOOTSTRAP_ADMIN_USERNAME and APP_BOOTSTRAP_ADMIN_PASSWORD must both be set.");
        }
        if (users.existsByRole(Role.ADMIN)) {
            log.info("initial admin bootstrap skipped because an admin account already exists");
            return;
        }
        if (username.length() > 64 || password.length() < 12 || password.length() > 128 || password.equalsIgnoreCase(username)) {
            throw new IllegalStateException("APP_BOOTSTRAP_ADMIN_PASSWORD does not meet the password rules.");
        }
        if (!argon2Gate.tryEnter()) {
            throw new IllegalStateException("Argon2 concurrency limit rejected initial admin hashing.");
        }
        String hash;
        try {
            hash = passwordEncoder.encode(password);
        } finally {
            argon2Gate.exit();
        }
        LocalDateTime now = LocalDateTime.now();
        AppUser admin = new AppUser();
        admin.setUsername(username);
        admin.setPasswordHash(hash);
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin.setMustChangePassword(true);
        admin.setFailedAttemptCount(0);
        admin.setTokenVersion(0);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        users.save(admin);
        log.info("initial admin account created");
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
