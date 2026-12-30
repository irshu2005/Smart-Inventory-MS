package com.smartinventory.identity.web;

import com.smartinventory.identity.domain.Role;

import java.time.LocalDateTime;

public record UserResponse(
        long id,
        String username,
        Role role,
        boolean active,
        boolean mustChangePassword,
        int failedAttemptCount,
        LocalDateTime lockedUntil,
        LocalDateTime lastLoginAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}