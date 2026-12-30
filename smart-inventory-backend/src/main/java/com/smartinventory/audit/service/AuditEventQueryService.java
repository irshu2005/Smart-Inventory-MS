package com.smartinventory.audit.service;

import com.smartinventory.audit.domain.AuditEvent;
import com.smartinventory.audit.repo.AuditEventRepository;
import com.smartinventory.audit.web.AuditEventResponse;
import com.smartinventory.common.exception.ApiException;
import com.smartinventory.master.web.PageResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class AuditEventQueryService {

    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final AuditEventRepository events;

    public AuditEventQueryService(AuditEventRepository events) {
        this.events = events;
    }

    public PageResponse<AuditEventResponse> list(
            Integer page,
            Integer size,
            String action,
            String entityType,
            Long actorUserId,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        int resolvedPage = page == null ? 0 : page;
        int resolvedSize = size == null ? DEFAULT_SIZE : size;
        if (resolvedPage < 0 || resolvedSize < 1 || resolvedSize > MAX_SIZE) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        PageRequest pageable = PageRequest.of(resolvedPage, resolvedSize, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Specification<AuditEvent> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (action != null && !action.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("action")), contains(action), '\\'));
            }
            if (entityType != null && !entityType.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("entityType")), entityType.trim().toUpperCase(Locale.ROOT)));
            }
            if (actorUserId != null) {
                predicates.add(cb.equal(root.get("actor").get("id"), actorUserId));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay()));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), toDate.atTime(LocalTime.MAX)));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<AuditEvent> result = events.findAll(spec, pageable);
        List<AuditEventResponse> items = result.getContent().stream().map(e -> new AuditEventResponse(
                e.getId(),
                e.getActor() == null ? null : e.getActor().getId(),
                e.getActor() == null ? null : e.getActor().getUsername(),
                e.getAction(),
                e.getEntityType(),
                e.getEntityId(),
                e.getCreatedAt(),
                e.getIpAddress(),
                e.getDetail()
        )).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private static String contains(String raw) {
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}