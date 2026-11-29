package com.smartinventory.master.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VendorRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 500) String address,
        @Size(max = 32) String phone
) {
}
