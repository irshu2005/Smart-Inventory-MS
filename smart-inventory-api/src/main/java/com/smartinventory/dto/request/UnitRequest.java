package com.smartinventory.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UnitRequest {

    @NotBlank(message = "Unit name is required")
    private String value;
}
