package com.smartinventory.master.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * {@code lowStockThreshold} is optional. When it is omitted, create stores 0 and update keeps the stored value.
 */
public record CategoryRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull Boolean returnable,
        @NotNull List<@Size(max = 120) String> attributes,
        @Min(0) Integer lowStockThreshold
) {
}
