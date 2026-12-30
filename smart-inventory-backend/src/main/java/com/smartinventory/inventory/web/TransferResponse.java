package com.smartinventory.inventory.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record TransferResponse(
        long id,
        String requestNumber,
        long branchOfficeId,
        String branchOfficeName,
        LocalDate transferDate,
        long createdById,
        String createdByUsername,
        LocalDateTime createdAt,
        List<TransferLineResponse> lines
) {
}