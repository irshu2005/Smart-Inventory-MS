package com.smartinventory.master.web;

public record BranchOfficeResponse(
        long id,
        String name,
        String address,
        String district,
        String phone,
        boolean active
) {
}
