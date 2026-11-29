package com.smartinventory.identity.service;

import com.smartinventory.common.exception.ApiException;
import com.smartinventory.config.AppProperties;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.identity.security.JwtService;
import com.smartinventory.identity.web.AccessTokenResponse;
import com.smartinventory.identity.web.LoginRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class AuthenticationService {

    static final String GENERIC_FAILURE = "Invalid username or password";

    private final AppUserRepository users;
    private final Argon2PasswordEncoder passwordEncoder;
    private final Argon2Gate argon2Gate;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final AppProperties properties;
    private final AtomicInteger unknownUsernamePasswordChecks;
    private volatile String dummyPasswordHash;

    public AuthenticationService(
            AppUserRepository users,
            Argon2PasswordEncoder passwordEncoder,
            Argon2Gate argon2Gate,
            JwtService jwtService,
            RefreshTokenService refreshTokens,
            AppProperties properties,
            AtomicInteger unknownUsernamePasswordChecks
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.argon2Gate = argon2Gate;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.properties = properties;
        this.unknownUsernamePasswordChecks = unknownUsernamePasswordChecks;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginOutcome login(LoginRequest request) {
        AppUser user = users.findByUsernameForUpdate(request.username()).orElse(null);
        if (user == null) {
            matches(request.password(), dummyHash());
            unknownUsernamePasswordChecks.incrementAndGet();
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC_FAILURE);
        }
        boolean passwordMatches = matches(request.password(), user.getPasswordHash());
        LocalDateTime now = LocalDateTime.now();
        if (isLocked(user, now) || !user.isActive() || !passwordMatches) {
            if (!passwordMatches && user.isActive() && !isLocked(user, now)) {
                registerFailure(user, now);
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC_FAILURE);
        }
        user.setFailedAttemptCount(0);
        user.setLockedUntil(null);
        user.setLastLoginAt(now);
        user.setUpdatedAt(now);
        RefreshTokenService.Issued issued = refreshTokens.issueForLogin(user);
        return new LoginOutcome(new AccessTokenResponse(jwtService.issue(user)), issued.rawToken());
    }

    private String dummyHash() {
        String existing = dummyPasswordHash;
        if (existing != null) {
            return existing;
        }
        synchronized (this) {
            if (dummyPasswordHash == null) {
                dummyPasswordHash = encode(UUID.randomUUID().toString());
            }
            return dummyPasswordHash;
        }
    }

    private void registerFailure(AppUser user, LocalDateTime now) {
        int attempts = user.getFailedAttemptCount() + 1;
        user.setFailedAttemptCount(attempts);
        user.setUpdatedAt(now);
        if (attempts >= properties.getLockoutMaxAttempts()) {
            user.setLockedUntil(now.plus(properties.getLockoutDuration()));
        }
    }

    private static boolean isLocked(AppUser user, LocalDateTime now) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(now);
    }

    private boolean matches(String rawPassword, String hash) {
        if (!argon2Gate.tryEnter()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The server is busy. Try again shortly.");
        }
        try {
            return passwordEncoder.matches(rawPassword, hash);
        } finally {
            argon2Gate.exit();
        }
    }

    private String encode(String rawPassword) {
        if (!argon2Gate.tryEnter()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "The server is busy. Try again shortly.");
        }
        try {
            return passwordEncoder.encode(rawPassword);
        } finally {
            argon2Gate.exit();
        }
    }

    public record LoginOutcome(AccessTokenResponse body, String refreshToken) {
    }
}
