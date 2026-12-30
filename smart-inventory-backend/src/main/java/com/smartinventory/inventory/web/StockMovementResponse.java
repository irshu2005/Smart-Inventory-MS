package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.MovementType;

import java.time.LocalDateTime;

public record StockMovementResponse(
        long id,
        long stockLotId,
        String stockLotName,
        MovementType movementType,
        int quantityDelta,
        int repairDelta,
        int writtenOffDelta,
        int exemptDelta,
        String documentType,
        Long documentId,
        Long createdById,
        String createdByUsername,
        LocalDateTime createdAt,
        String note
) {
}