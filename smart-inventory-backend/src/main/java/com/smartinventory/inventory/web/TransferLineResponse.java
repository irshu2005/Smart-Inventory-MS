package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.TransferLineStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransferLineResponse(
        long id,
        long transferId,
        String requestNumber,
        LocalDate transferDate,
        long branchOfficeId,
        String branchOfficeName,
        long stockLotId,
        String stockLotName,
        long categoryId,
        String categoryName,
        boolean categoryReturnable,
        String unitName,
        int quantity,
        BigDecimal rate,
        int outstandingQuantity,
        TransferLineStatus status
) {
}