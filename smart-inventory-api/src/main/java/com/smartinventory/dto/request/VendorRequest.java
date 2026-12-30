package com.smartinventory.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VendorRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Address is required")
    private String address;

    @Size(max = 10, message = "Phone number must be at most 10 digits")
    @Pattern(regexp = "^\\d*$", message = "Phone number must contain digits only")
    private String phoneNumber;
}
