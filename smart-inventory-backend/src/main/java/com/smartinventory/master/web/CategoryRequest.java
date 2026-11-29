package com.smartinventory.master.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CategoryRequest(
        @NotBlank @Size(max = 150) String name,
        @NotNull Boolean returnable,
        @NotNull List<@Size(max = 120) String> attributes
) {
}
