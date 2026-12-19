package com.smartinventory.inventory.web;

import com.smartinventory.inventory.service.StockLotService;
import com.smartinventory.master.web.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/stock-lots")
public class StockLotController {

    private final StockLotService lots;

    public StockLotController(StockLotService lots) {
        this.lots = lots;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<StockLotResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long vendorId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) LocalDate purchaseFrom,
            @RequestParam(required = false) LocalDate purchaseTo,
            @RequestParam(required = false) String rackNo,
            @RequestParam(required = false) Boolean available
    ) {
        return lots.list(page, size, sort, name, categoryId, vendorId, year, purchaseFrom, purchaseTo, rackNo, available);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public StockLotResponse get(@PathVariable long id) {
        return lots.get(id);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER')")
    public StockLotResponse create(@Valid @RequestBody StockLotRequest request, HttpServletRequest http) {
        return lots.create(request, http);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER')")
    public StockLotResponse update(@PathVariable long id, @Valid @RequestBody StockLotRequest request, HttpServletRequest http) {
        return lots.update(id, request, http);
    }
}
