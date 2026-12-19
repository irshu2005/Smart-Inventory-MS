package com.smartinventory.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

@Getter
@Setter
public class ItemRequest {

    private String purchaseOrderNo;

    @NotBlank(message = "Name is required")
    private String name;

    @NotNull(message = "Category is required")
    private Integer categoryId;

    @NotNull(message = "Vendor is required")
    private Integer vendorId;
    private Integer unitId;

    private String partsNumber;
    private String serialNumber;
    private String rackNo;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be greater than 0")
    private Integer quantity;

    @DecimalMin(value = "0.00", message = "Rate cannot be negative")
    private BigDecimal rate;

    @NotNull(message = "Purchase date is required")
    private Date purchaseDate;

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
