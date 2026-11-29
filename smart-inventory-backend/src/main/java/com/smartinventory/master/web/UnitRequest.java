package com.smartinventory.master.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnitRequest(@NotBlank @Size(max = 150) String name) {
}
