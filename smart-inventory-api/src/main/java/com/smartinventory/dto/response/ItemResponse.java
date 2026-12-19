package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.Date;

@Getter
@Builder
public class ItemResponse {

    private final Integer id;
    private final String purchaseOrderNo;
    private final String name;
    private final Integer categoryId;
    private final String categoryName;
    private final int categoryType;
    private final String specificationText;
    private final String specification1;
    private final String specification2;
    private final String specification3;
    private final String specification4;
    private final String specification5;
    private final String specification6;
    private final String specification7;
    private final String specification8;
    private final String specification9;
    private final String specification10;
    private final String partsNumber;
    private final String serialNumber;
    private final String rackNo;
    private final Date purchaseDate;
    private final Date addedDate;
    private final Integer vendorId;
    private final String vendorName;
    private final int originalQuantity;
    private final int quantity;
    private final BigDecimal rate;
    private final BigDecimal total;
    private final Integer unitId;
    private final String unitValue;
    private final int addedType;
    private final String addedTypeLabel;
}
