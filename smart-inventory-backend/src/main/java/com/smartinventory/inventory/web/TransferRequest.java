package com.smartinventory.inventory.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record TransferRequest(
        @NotBlank @Size(max = 64) String requestNumber,
        @NotNull Long branchOfficeId,
        @NotNull LocalDate transferDate,
        @NotEmpty @Size(max = 100) List<@Valid TransferLineRequest> lines
) {
}