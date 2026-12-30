package com.smartinventory.inventory.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TransferLineRequest(
        @NotNull Long stockLotId,
        @Min(1) int quantity
) {
}