package com.smartinventory.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;
import java.util.List;

@Getter
@Setter
public class TransferRequest {

    @NotNull(message = "Transfer date is required")
    private Date transferDate;

    @NotNull(message = "Receiver office is required")
    private Integer branchOfficeId;

    private String requestNumber;

    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<Line> lines;

    @Getter
    @Setter
    public static class Line {

        @NotNull(message = "Item is required")
        private Integer itemId;

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be greater than 0")
        private Integer quantity;
    }
}
