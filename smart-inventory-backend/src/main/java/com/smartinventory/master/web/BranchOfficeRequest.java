package com.smartinventory.master.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchOfficeRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String address,
        @Size(max = 120) String district,
        @Size(max = 32) String phone
) {
}
