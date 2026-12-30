package com.smartinventory.inventory.service;

import com.smartinventory.inventory.domain.StockLot;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class StockLotSpecifications {

    private StockLotSpecifications() {
    }

    public static Specification<StockLot> matching(StockLotFilter filter) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.name() != null && !filter.name().isBlank()) {
                predicates.add(builder.like(
                        builder.lower(root.get("name")),
                        contains(filter.name()),
                        '\\'
                ));
            }
            if (filter.categoryId() != null) {
                predicates.add(builder.equal(root.get("category").get("id"), filter.categoryId()));
            }
            if (filter.vendorId() != null) {
                predicates.add(builder.equal(root.get("vendor").get("id"), filter.vendorId()));
            }
            if (filter.year() != null) {
                LocalDate start = LocalDate.of(filter.year(), 1, 1);
                LocalDate end = LocalDate.of(filter.year(), 12, 31);
                predicates.add(builder.between(root.get("purchaseDate"), start, end));
            }
            if (filter.purchaseFrom() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("purchaseDate"), filter.purchaseFrom()));
            }
            if (filter.purchaseTo() != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("purchaseDate"), filter.purchaseTo()));
            }
            if (filter.rackNo() != null && !filter.rackNo().isBlank()) {
                predicates.add(builder.equal(root.get("rackNo"), filter.rackNo().trim().toUpperCase(Locale.ROOT)));
            }
            if (Boolean.TRUE.equals(filter.available())) {
                predicates.add(builder.greaterThan(root.get("onHandQuantity"), 0));
            }
            if (predicates.isEmpty()) {
                return builder.conjunction();
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private static String contains(String raw) {
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
