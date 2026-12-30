package com.smartinventory.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangePasswordRequest {

    @NotBlank(message = "Current username is required")
    private String currentUsername;

    @NotBlank(message = "Current password is required")
    private String currentPassword;

    @NotBlank(message = "New username is required")
    private String newUsername;

    @NotBlank(message = "New password is required")
    private String newPassword;

    @NotBlank(message = "Confirm the new password")
    private String confirmPassword;
}
