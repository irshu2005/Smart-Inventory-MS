package com.smartinventory.identity.web;

import com.smartinventory.identity.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(min = 12, max = 128) String password,
        @NotNull Role role,
        Boolean mustChangePassword
) {
}