package com.smartinventory.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BranchOfficeRequest {

    @NotBlank(message = "Name is required")
    private String name;

    private String address;
    private String district;
    private String phoneNumber;
}
