package com.smartinventory.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class ItemReturnRequest {

    private String returnNumber;

    @NotEmpty(message = "At least one return line is required")
    @Valid
    private List<Line> lines;

    @Getter
    @Setter
    public static class Line {

        @NotNull(message = "Transfer is required")
        private Integer transferId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be greater than 0")
        private Integer quantity;

        @NotNull(message = "Goods status is required")
        @Min(value = 1, message = "Goods status is required")
        @Max(value = 4, message = "Goods status must be 1-4")
        private Integer damageStatus;
    }
}
