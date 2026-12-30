package com.smartinventory.inventory.service;

import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.StockMovement;
import com.smartinventory.inventory.repo.StockMovementRepository;
import com.smartinventory.inventory.web.StockMovementResponse;
import com.smartinventory.master.web.PageResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class StockMovementService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final StockMovementRepository movements;

    public StockMovementService(StockMovementRepository movements) {
        this.movements = movements;
    }

    public PageResponse<StockMovementResponse> list(
            Integer page,
            Integer size,
            Long stockLotId,
            MovementType movementType,
            String documentType,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw StockRules.invalid();
        }
        int resolvedPage = page == null ? 0 : page;
        int resolvedSize = size == null ? DEFAULT_SIZE : size;
        if (resolvedPage < 0 || resolvedSize < 1 || resolvedSize > MAX_SIZE) {
            throw StockRules.invalid();
        }
        PageRequest pageable = PageRequest.of(resolvedPage, resolvedSize, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Specification<StockMovement> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (stockLotId != null) {
                predicates.add(cb.equal(root.get("stockLot").get("id"), stockLotId));
            }
            if (movementType != null) {
                predicates.add(cb.equal(root.get("movementType"), movementType));
            }
            if (documentType != null && !documentType.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("documentType")), documentType.trim().toUpperCase(Locale.ROOT)));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay()));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate.atTime(LocalTime.MAX)));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<StockMovement> result = movements.findAll(spec, pageable);
        List<StockMovementResponse> items = result.getContent().stream().map(StockMovementService::toResponse).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public List<StockMovementResponse> recent(int limit) {
        PageRequest pageable = PageRequest.of(0, limit, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return movements.findAll(pageable).getContent().stream().map(StockMovementService::toResponse).toList();
    }

    public static StockMovementResponse toResponse(StockMovement m) {
        return new StockMovementResponse(
                m.getId(),
                m.getStockLot().getId(),
                m.getStockLot().getName(),
                m.getMovementType(),
                m.getQuantityDelta(),
                m.getRepairDelta(),
                m.getWrittenOffDelta(),
                m.getExemptDelta(),
                m.getDocumentType(),
                m.getDocumentId(),
                m.getCreatedBy() == null ? null : m.getCreatedBy().getId(),
                m.getCreatedBy() == null ? null : m.getCreatedBy().getUsername(),
                m.getCreatedAt(),
                m.getNote()
        );
    }
}