package com.smartinventory.inventory.web;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ItemReturnResponse(
        long id,
        String returnNumber,
        LocalDate returnDate,
        long createdById,
        String createdByUsername,
        LocalDateTime createdAt,
        List<ItemReturnLineResponse> lines
) {
}