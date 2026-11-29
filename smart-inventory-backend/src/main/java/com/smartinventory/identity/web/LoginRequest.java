package com.smartinventory.identity.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@LoginPasswordPolicy
public record LoginRequest(
        @NotBlank @Size(max = 64) String username,
        @NotBlank @Size(min = 12, max = 128) String password
) {
}
