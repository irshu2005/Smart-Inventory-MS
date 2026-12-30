package com.smartinventory.inventory.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record StockLotRequest(
        @NotBlank @Size(max = 200) String name,
        @NotNull Long categoryId,
        @NotNull Long vendorId,
        @NotNull Long unitId,
        @NotBlank @Size(max = 64) String purchaseOrderNo,
        @NotNull LocalDate purchaseDate,
        @NotNull @Min(0) Integer quantity,
        @NotNull @DecimalMin(value = "0") @Digits(integer = 12, fraction = 2) BigDecimal rate,
        @NotNull List<@Valid AttributeValueRequest> attributes,
        @Size(max = 64) String rackNo,
        @Size(max = 64) String partsNumber,
        @Size(max = 64) String serialNumber
) {
}
