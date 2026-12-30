package com.smartinventory.controller;

import com.smartinventory.dto.request.BranchOfficeRequest;
import com.smartinventory.dto.response.BranchOfficeResponse;
import com.smartinventory.service.BranchOfficeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/branch-offices")
public class BranchOfficeController {

    private final BranchOfficeService branchOfficeService;

    public BranchOfficeController(BranchOfficeService branchOfficeService) {
        this.branchOfficeService = branchOfficeService;
    }

    @GetMapping
    public List<BranchOfficeResponse> findAll() {
        return branchOfficeService.findAll();
    }

    @GetMapping("/{id}")
    public BranchOfficeResponse findById(@PathVariable Integer id) {
        return branchOfficeService.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BranchOfficeResponse create(@Valid @RequestBody BranchOfficeRequest request) {
        return branchOfficeService.create(request);
    }

    @PutMapping("/{id}")
    public BranchOfficeResponse update(@PathVariable Integer id, @Valid @RequestBody BranchOfficeRequest request) {
        return branchOfficeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        branchOfficeService.delete(id);
    }
}
