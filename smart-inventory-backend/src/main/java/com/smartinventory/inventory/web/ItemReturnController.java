package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.inventory.service.ItemReturnService;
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

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/returns")
public class ItemReturnController {

    private final ItemReturnService service;

    public ItemReturnController(ItemReturnService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<ItemReturnResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String returnNumber,
            @RequestParam(required = false) Long branchOfficeId,
            @RequestParam(required = false) ReturnCondition condition,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        return service.list(page, size, returnNumber, branchOfficeId, condition, fromDate, toDate);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public ItemReturnResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER')")
    public ItemReturnResponse create(@Valid @RequestBody ItemReturnRequest request, HttpServletRequest httpRequest) {
        return service.create(request, httpRequest);
    }
}