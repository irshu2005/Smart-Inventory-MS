package com.smartinventory.inventory.web;

import com.smartinventory.inventory.domain.ReturnCondition;

public record ItemReturnLineResponse(
        long id,
        long transferLineId,
        long transferId,
        String requestNumber,
        long branchOfficeId,
        String branchOfficeName,
        long stockLotId,
        String stockLotName,
        String categoryName,
        String unitName,
        int quantity,
        ReturnCondition condition
) {
}