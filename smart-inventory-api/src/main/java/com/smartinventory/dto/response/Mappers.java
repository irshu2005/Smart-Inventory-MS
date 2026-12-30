package com.smartinventory.dto.response;

import com.smartinventory.entity.Category;
import com.smartinventory.entity.Item;
import com.smartinventory.entity.Specification;
import com.smartinventory.entity.Transfer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class Mappers {

    private Mappers() {
    }

    public static CategoryResponse toCategory(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .categoryName(category.getCategoryName())
                .categoryType(category.getCategoryType())
                .categoryTypeLabel(category.getCategoryType() == Category.TYPE_NON_RETURNABLE
                        ? "Non Returnable" : "Returnable")
                .specification1(category.getSpecification1())
                .specification2(category.getSpecification2())
                .specification3(category.getSpecification3())
                .specification4(category.getSpecification4())
                .specification5(category.getSpecification5())
                .specification6(category.getSpecification6())
                .specification7(category.getSpecification7())
                .specification8(category.getSpecification8())
                .specification9(category.getSpecification9())
                .specification10(category.getSpecification10())
                .lastModifiedDate(category.getLastModifiedDate())
                .build();
    }

    public static ItemResponse toItem(Item item) {
        BigDecimal rate = item.getRate() == null ? BigDecimal.ZERO : item.getRate();
        String addedTypeLabel = item.getAddedType() == Item.ADD_TYPE_NEW_ENTRY ? "Purchase Stock" : "Returned Stock";
        Specification spec = item.getSpecification();
        return ItemResponse.builder()
                .id(item.getId())
                .purchaseOrderNo(item.getPurchaseOrderNo())
                .name(item.getName())
                .categoryId(item.getCategory() != null ? item.getCategory().getId() : null)
                .categoryName(item.getCategory() != null ? item.getCategory().getCategoryName() : null)
                .categoryType(item.getCategory() != null ? item.getCategory().getCategoryType() : 0)
                .specificationText(specificationString(item))
                .specification1(spec == null ? null : spec.getSpecification1())
                .specification2(spec == null ? null : spec.getSpecification2())
                .specification3(spec == null ? null : spec.getSpecification3())
                .specification4(spec == null ? null : spec.getSpecification4())
                .specification5(spec == null ? null : spec.getSpecification5())
                .specification6(spec == null ? null : spec.getSpecification6())
                .specification7(spec == null ? null : spec.getSpecification7())
                .specification8(spec == null ? null : spec.getSpecification8())
                .specification9(spec == null ? null : spec.getSpecification9())
                .specification10(spec == null ? null : spec.getSpecification10())
                .partsNumber(item.getPartsNumber())
                .serialNumber(item.getSerialNumber())
                .rackNo(item.getRackNo())
                .purchaseDate(item.getPurchaseDate())
                .addedDate(item.getAddedDate())
                .vendorId(item.getVendor() != null ? item.getVendor().getId() : null)
                .vendorName(item.getVendor() != null ? item.getVendor().getName() : null)
                .originalQuantity(item.getOriginalQuantity())
                .quantity(item.getQuantity())
                .rate(rate)
                .total(rate.multiply(BigDecimal.valueOf(item.getQuantity())))
                .unitId(item.getUnitsString() != null ? item.getUnitsString().getId() : null)
                .unitValue(item.getUnitsString() != null ? item.getUnitsString().getValue() : null)
                .addedType(item.getAddedType())
                .addedTypeLabel(addedTypeLabel)
                .build();
    }

    public static TransferResponse toTransfer(Transfer transfer) {
        Item item = transfer.getItem();
        return TransferResponse.builder()
                .id(transfer.getId())
                .itemId(item != null ? item.getId() : null)
                .itemName(item != null ? item.getName() : null)
                .categoryName(item != null && item.getCategory() != null ? item.getCategory().getCategoryName() : null)
                .specificationText(item != null ? specificationString(item) : null)
                .transferDate(transfer.getTransferDate())
                .branchOfficeId(transfer.getBranchOffice() != null ? transfer.getBranchOffice().getId() : null)
                .branchOfficeName(transfer.getBranchOffice() != null ? transfer.getBranchOffice().getName() : null)
                .branchOfficeAddress(transfer.getBranchOffice() != null ? transfer.getBranchOffice().getAddress() : null)
                .requestNumber(transfer.getTransferRequestNumber())
                .quantity(transfer.getQuantity())
                .remainingQtyToReturn(transfer.getRemainingQtyToReturn())
                .status(transfer.getStatus())
                .rate(transfer.getRate())
                .unitValue(item != null && item.getUnitsString() != null ? item.getUnitsString().getValue() : null)
                .build();
    }

    public static String specificationString(Item item) {
        if (item.getSpecification() == null || item.getCategory() == null) {
            return "NO SPECS";
        }
        Category category = item.getCategory();
        Specification spec = item.getSpecification();
        List<String> parts = new ArrayList<>();
        addSpec(parts, category.getSpecification1(), spec.getSpecification1());
        addSpec(parts, category.getSpecification2(), spec.getSpecification2());
        addSpec(parts, category.getSpecification3(), spec.getSpecification3());
        addSpec(parts, category.getSpecification4(), spec.getSpecification4());
        addSpec(parts, category.getSpecification5(), spec.getSpecification5());
        addSpec(parts, category.getSpecification6(), spec.getSpecification6());
        addSpec(parts, category.getSpecification7(), spec.getSpecification7());
        addSpec(parts, category.getSpecification8(), spec.getSpecification8());
        addSpec(parts, category.getSpecification9(), spec.getSpecification9());
        addSpec(parts, category.getSpecification10(), spec.getSpecification10());
        return parts.isEmpty() ? "NO SPECS" : String.join(" , ", parts);
    }

    private static void addSpec(List<String> parts, String label, String value) {
        if (notEmpty(label) && notEmpty(value)) {
            parts.add(label + " : " + value);
        }
    }

    private static boolean notEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
