package com.smartinventory.master.web;

import com.smartinventory.master.service.UnitService;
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
@RequestMapping("/api/v1/units")
public class UnitController {

    private final UnitService units;

    public UnitController(UnitService units) {
        this.units = units;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public PageResponse<UnitResponse> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) Boolean active
    ) {
        return units.list(page, size, sort, active);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public UnitResponse get(@PathVariable long id) {
        return units.get(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse create(@Valid @RequestBody UnitRequest request, HttpServletRequest http) {
        return units.create(request, http);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse update(@PathVariable long id, @Valid @RequestBody UnitRequest request, HttpServletRequest http) {
        return units.update(id, request, http);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse deactivate(@PathVariable long id, HttpServletRequest http) {
        return units.deactivate(id, http);
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public UnitResponse activate(@PathVariable long id, HttpServletRequest http) {
        return units.activate(id, http);
    }
}
