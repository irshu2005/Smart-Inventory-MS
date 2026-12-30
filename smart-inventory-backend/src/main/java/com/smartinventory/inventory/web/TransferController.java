package com.smartinventory.inventory.web;

import com.smartinventory.inventory.service.TransferService;
import com.smartinventory.master.web.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransferService service;

    public TransferController(TransferService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<TransferResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String requestNumber,
            @RequestParam(required = false) Long branchOfficeId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String lotName,
            @RequestParam(required = false) String status
    ) {
        return service.list(page, size, requestNumber, branchOfficeId, fromDate, toDate, lotName, status);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public TransferResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping("/open-lines")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<TransferLineResponse> listOpenLines(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Boolean returnableOnly,
            @RequestParam(required = false) Long branchOfficeId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String itemName,
            @RequestParam(required = false) String requestNumber,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        return service.listOpenLines(page, size, returnableOnly, branchOfficeId, categoryId, itemName, requestNumber, fromDate, toDate);
    }

    @GetMapping("/{id}/movements")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public List<StockMovementResponse> movements(@PathVariable long id) {
        return service.movements(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER')")
    public TransferResponse create(@Valid @RequestBody TransferRequest request, HttpServletRequest httpRequest) {
        return service.create(request, httpRequest);
    }
}