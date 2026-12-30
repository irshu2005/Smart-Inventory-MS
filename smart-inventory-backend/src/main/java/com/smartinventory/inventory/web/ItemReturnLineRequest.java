package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.ReturnCondition;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ItemReturnLineRequest(
        @NotNull Long transferLineId,
        @Min(1) int quantity,
        @NotNull ReturnCondition condition
) {
}