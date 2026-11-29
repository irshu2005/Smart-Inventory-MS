package com.smartinventory.identity.service;

import com.smartinventory.common.exception.ApiException;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.identity.web.ChangePasswordRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class PasswordChangeService {

    private final AppUserRepository users;
    private final Argon2PasswordEncoder passwordEncoder;
    private final Argon2Gate argon2Gate;
    private final RefreshTokenService refreshTokens;

    public PasswordChangeService(
            AppUserRepository users,
            Argon2PasswordEncoder passwordEncoder,
            Argon2Gate argon2Gate,
            RefreshTokenService refreshTokens
    ) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.argon2Gate = argon2Gate;
        this.refreshTokens = refreshTokens;
    }

    @Transactional
    public void changePassword(long userId, ChangePasswordRequest request) {
        rejectOversized(request.currentPassword());
        rejectOversized(request.newPassword());
        AppUser user = users.findById(userId).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication is required"));
        if (request.newPassword().length() < 12 || request.newPassword().equalsIgnoreCase(user.getUsername())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        if (!matches(request.currentPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, AuthenticationService.GENERIC_FAILURE);
        }
        user.setPasswordHash(encode(request.newPassword()));
        user.setMustChangePassword(false);
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setFailedAttemptCount(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(LocalDateTime.now());
        refreshTokens.revokeUserSessions(user.getId());
    }

    private void rejectOversized(String value) {
        if (value != null && value.length() > 128) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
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
}
