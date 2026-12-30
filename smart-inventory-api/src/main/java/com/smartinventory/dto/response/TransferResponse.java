package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.Date;

@Getter
@Builder
public class TransferResponse {

    private final Integer id;
    private final Integer itemId;
    private final String itemName;
    private final String categoryName;
    private final String specificationText;
    private final Date transferDate;
    private final Integer branchOfficeId;
    private final String branchOfficeName;
    private final String branchOfficeAddress;
    private final String requestNumber;
    private final int quantity;
    private final int remainingQtyToReturn;
    private final int status;
    private final BigDecimal rate;
    private final String unitValue;
}
