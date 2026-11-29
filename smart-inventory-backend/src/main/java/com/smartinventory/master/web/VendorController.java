package com.smartinventory.master.web;

import com.smartinventory.master.service.VendorService;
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
@RequestMapping("/api/v1/vendors")
public class VendorController {

    private final VendorService vendors;

    public VendorController(VendorService vendors) {
        this.vendors = vendors;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<VendorResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Boolean active
    ) {
        return vendors.list(page, size, sort, active);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public VendorResponse get(@PathVariable long id) {
        return vendors.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public VendorResponse create(@Valid @RequestBody VendorRequest request, HttpServletRequest http) {
        return vendors.create(request, http);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public VendorResponse update(@PathVariable long id, @Valid @RequestBody VendorRequest request, HttpServletRequest http) {
        return vendors.update(id, request, http);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public VendorResponse deactivate(@PathVariable long id, HttpServletRequest http) {
        return vendors.deactivate(id, http);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public VendorResponse activate(@PathVariable long id, HttpServletRequest http) {
        return vendors.activate(id, http);
    }
}
