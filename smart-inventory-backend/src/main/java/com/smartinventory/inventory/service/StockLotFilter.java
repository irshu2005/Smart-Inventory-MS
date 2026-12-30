package com.smartinventory.inventory.service;

import java.time.LocalDate;

public record StockLotFilter(
        String name,
        Long categoryId,
        Long vendorId,
        Integer year,
        LocalDate purchaseFrom,
        LocalDate purchaseTo,
        String rackNo,
        Boolean available
) {
}
