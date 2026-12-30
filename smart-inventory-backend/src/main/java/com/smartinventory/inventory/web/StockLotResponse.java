package com.smartinventory.inventory.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record StockLotResponse(
        long id,
        String name,
        long categoryId,
        String categoryName,
        long vendorId,
        String vendorName,
        long unitId,
        String unitName,
        String purchaseOrderNo,
        LocalDate purchaseDate,
        String rackNo,
        String partsNumber,
        String serialNumber,
        BigDecimal rate,
        int originalQuantity,
        int onHandQuantity,
        int repairQuantity,
        int writtenOffQuantity,
        int exemptQuantity,
        boolean active,
        List<AttributeValueResponse> attributes
) {
}
