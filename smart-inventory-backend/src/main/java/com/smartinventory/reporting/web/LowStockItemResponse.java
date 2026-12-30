package com.smartinventory.reporting.web;

public record LowStockItemResponse(
        long stockLotId,
        String name,
        String categoryName,
        String unitName,
        int onHandQuantity,
        int threshold
) {
}