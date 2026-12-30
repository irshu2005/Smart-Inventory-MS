package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.service.StockMovementService;
import com.smartinventory.master.web.PageResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/stock-movements")
public class StockMovementController {

    private final StockMovementService service;

    public StockMovementController(StockMovementService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<StockMovementResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long stockLotId,
            @RequestParam(required = false) MovementType movementType,
            @RequestParam(required = false) String documentType,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        return service.list(page, size, stockLotId, movementType, documentType, fromDate, toDate);
    }
}