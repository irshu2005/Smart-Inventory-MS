package com.smartinventory.master.web;

import com.smartinventory.master.service.BranchOfficeService;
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

@RestController
@RequestMapping("/api/v1/branch-offices")
public class BranchOfficeController {

    private final BranchOfficeService offices;

    public BranchOfficeController(BranchOfficeService offices) {
        this.offices = offices;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<BranchOfficeResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Boolean active
    ) {
        return offices.list(page, size, sort, active);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public BranchOfficeResponse get(@PathVariable long id) {
        return offices.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public BranchOfficeResponse create(@Valid @RequestBody BranchOfficeRequest request, HttpServletRequest http) {
        return offices.create(request, http);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public BranchOfficeResponse update(
            @PathVariable long id,
            @Valid @RequestBody BranchOfficeRequest request,
            HttpServletRequest http
    ) {
        return offices.update(id, request, http);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public BranchOfficeResponse deactivate(@PathVariable long id, HttpServletRequest http) {
        return offices.deactivate(id, http);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public BranchOfficeResponse activate(@PathVariable long id, HttpServletRequest http) {
        return offices.activate(id, http);
    }
}
