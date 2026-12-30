package com.smartinventory.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryRequest {

    @NotBlank(message = "Name is required")
    private String categoryName;

    @NotNull(message = "Category type is required")
    @Min(value = 1, message = "Category type must be 1 (returnable) or 2 (non-returnable)")
    @Max(value = 2, message = "Category type must be 1 (returnable) or 2 (non-returnable)")
    private Integer categoryType;

    @NotBlank(message = "At least one specification is required")
    private String specification1;

    private String specification2;
    private String specification3;
    private String specification4;
    private String specification5;
    private String specification6;
    private String specification7;
    private String specification8;
    private String specification9;
    private String specification10;
}
