package com.smartinventory.inventory.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AttributeValueRequest(
        @NotNull @Min(1) Integer position,
        @NotNull @Size(max = 255) String value
) {
}
