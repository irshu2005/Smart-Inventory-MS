package com.smartinventory.identity.web;

import com.smartinventory.identity.domain.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateUserRequest(
        @NotNull Role role,
        @NotNull Boolean active
) {
}