package com.smartinventory.inventory.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.StockMovement;
import com.smartinventory.inventory.domain.Transfer;
import com.smartinventory.inventory.domain.TransferLine;
import com.smartinventory.inventory.domain.TransferLineStatus;
import com.smartinventory.inventory.repo.ItemReturnLineRepository;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.StockMovementRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.inventory.repo.TransferRepository;
import com.smartinventory.inventory.web.TransferLineRequest;
import com.smartinventory.inventory.web.StockMovementResponse;
import com.smartinventory.inventory.web.TransferLineResponse;
import com.smartinventory.inventory.web.TransferRequest;
import com.smartinventory.inventory.web.TransferResponse;
import com.smartinventory.master.domain.BranchOffice;
import com.smartinventory.master.repo.BranchOfficeRepository;
import com.smartinventory.master.web.PageResponse;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class TransferService {

    private static final String ENTITY = "TRANSFER";
    private static final String DOCUMENT = "TRANSFER";
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final TransferRepository transfers;
    private final TransferLineRepository transferLines;
    private final StockLotRepository lots;
    private final StockMovementRepository movements;
    private final ItemReturnLineRepository returnLines;
    private final BranchOfficeRepository branchOffices;
    private final AppUserRepository users;
    private final AuditWriter audit;

    public TransferService(
            TransferRepository transfers,
            TransferLineRepository transferLines,
            StockLotRepository lots,
            StockMovementRepository movements,
            ItemReturnLineRepository returnLines,
            BranchOfficeRepository branchOffices,
            AppUserRepository users,
            AuditWriter audit
    ) {
        this.transfers = transfers;
        this.transferLines = transferLines;
        this.lots = lots;
        this.movements = movements;
        this.returnLines = returnLines;
        this.branchOffices = branchOffices;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<TransferResponse> list(
            Integer page,
            Integer size,
            String requestNumber,
            Long branchOfficeId,
            LocalDate fromDate,
            LocalDate toDate,
            String lotName,
            String status
    ) {
        Specification<Transfer> spec = transferSpec(requestNumber, branchOfficeId, fromDate, toDate, lotName, status);
        PageRequest pageable = pageRequest(page, size, Sort.by(Sort.Order.desc("transferDate"), Sort.Order.desc("id")));
        Page<Transfer> result = transfers.findAll(spec, pageable);
        List<Long> ids = result.getContent().stream().map(Transfer::getId).toList();
        Map<Long, List<TransferLine>> linesByTransfer = new HashMap<>();
        if (!ids.isEmpty()) {
            for (TransferLine line : transferLines.findByTransfer_IdInOrderByIdAsc(ids)) {
                linesByTransfer.computeIfAbsent(line.getTransfer().getId(), k -> new ArrayList<>()).add(line);
            }
        }
        List<TransferResponse> items = result.getContent().stream()
                .map(t -> toResponse(t, linesByTransfer.getOrDefault(t.getId(), List.of())))
                .toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    private Specification<Transfer> transferSpec(
            String requestNumber,
            Long branchOfficeId,
            LocalDate fromDate,
            LocalDate toDate,
            String lotName,
            String status
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw StockRules.invalid();
        }
        String normalizedStatus = normalizeStatus(status);
        Specification<Transfer> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (requestNumber != null && !requestNumber.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("requestNumber")), contains(requestNumber), '\\'));
            }
            if (branchOfficeId != null) {
                predicates.add(cb.equal(root.get("branchOffice").get("id"), branchOfficeId));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transferDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transferDate"), toDate));
            }
            if (lotName != null && !lotName.isBlank()) {
                Subquery<Long> lotSub = query.subquery(Long.class);
                Root<TransferLine> lineRoot = lotSub.from(TransferLine.class);
                lotSub.select(lineRoot.get("id")).where(
                        cb.equal(lineRoot.get("transfer").get("id"), root.get("id")),
                        cb.like(cb.lower(lineRoot.get("stockLot").get("name")), contains(lotName), '\\')
                );
                predicates.add(cb.exists(lotSub));
            }
            if (normalizedStatus != null) {
                Subquery<Long> openSub = query.subquery(Long.class);
                Root<TransferLine> openRoot = openSub.from(TransferLine.class);
                openSub.select(openRoot.get("id")).where(
                        cb.equal(openRoot.get("transfer").get("id"), root.get("id")),
                        cb.greaterThan(openRoot.get("outstandingQuantity"), 0)
                );
                if ("OPEN".equals(normalizedStatus)) {
                    predicates.add(cb.exists(openSub));
                } else {
                    predicates.add(cb.not(cb.exists(openSub)));
                }
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        return spec;
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String value = status.trim().toUpperCase(Locale.ROOT);
        if ("OPEN".equals(value) || "FULLY_RETURNED".equals(value)) {
            return value;
        }
        throw StockRules.invalid();
    }

    /** Transfer lines matching the transfer list filters, ordered by transfer date desc, capped for export. */
    @Transactional(readOnly = true)
    public List<TransferLine> findLinesForExport(
            String requestNumber,
            Long branchOfficeId,
            LocalDate fromDate,
            LocalDate toDate,
            String lotName,
            String status
    ) {
        Specification<Transfer> spec = transferSpec(requestNumber, branchOfficeId, fromDate, toDate, lotName, status);
        Page<Transfer> page = transfers.findAll(spec, PageRequest.of(0, 10_000, Sort.by(Sort.Order.desc("transferDate"), Sort.Order.desc("id"))));
        List<Long> ids = page.getContent().stream().map(Transfer::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, List<TransferLine>> byTransfer = new HashMap<>();
        for (TransferLine line : transferLines.findByTransfer_IdInOrderByIdAsc(ids)) {
            byTransfer.computeIfAbsent(line.getTransfer().getId(), k -> new ArrayList<>()).add(line);
        }
        List<TransferLine> ordered = new ArrayList<>();
        for (Long id : ids) {
            for (TransferLine line : byTransfer.getOrDefault(id, List.of())) {
                if (lotName != null && !lotName.isBlank()
                        && !line.getStockLot().getName().toLowerCase(Locale.ROOT).contains(lotName.trim().toLowerCase(Locale.ROOT))) {
                    continue;
                }
                ordered.add(line);
                if (ordered.size() >= 10_000) {
                    return ordered;
                }
            }
        }
        return ordered;
    }

    /** Movements recorded for this transfer and for returns against its lines. */
    @Transactional(readOnly = true)
    public List<StockMovementResponse> movements(long transferId) {
        if (!transfers.existsById(transferId)) {
            throw StockRules.missing();
        }
        List<Long> lineIds = transferLines.findByTransfer_IdOrderByIdAsc(transferId).stream().map(TransferLine::getId).toList();
        List<Long> returnIds = lineIds.isEmpty() ? List.of() : returnLines.findByTransferLine_IdIn(lineIds).stream()
                .map(rl -> rl.getItemReturn().getId()).distinct().toList();
        List<StockMovement> found = new ArrayList<>(movements.findByDocumentTypeAndDocumentIdOrderByIdAsc("TRANSFER", transferId));
        if (!returnIds.isEmpty()) {
            found.addAll(movements.findByDocumentTypeAndDocumentIdInOrderByIdAsc("ITEM_RETURN", returnIds));
        }
        found.sort(Comparator.comparing(StockMovement::getCreatedAt).thenComparing(StockMovement::getId).reversed());
        return found.stream().map(StockMovementService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TransferResponse get(long id) {
        Transfer transfer = transfers.findById(id).orElseThrow(StockRules::missing);
        List<TransferLine> lines = transferLines.findByTransfer_IdOrderByIdAsc(transfer.getId());
        return toResponse(transfer, lines);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransferLineResponse> listOpenLines(
            Integer page,
            Integer size,
            Boolean returnableOnly,
            Long branchOfficeId,
            Long categoryId,
            String itemName,
            String requestNumber,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw StockRules.invalid();
        }
        boolean onlyReturnable = returnableOnly == null || returnableOnly;
        PageRequest pageable = pageRequest(page, size, Sort.by(Sort.Order.desc("id")));
        Specification<TransferLine> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), TransferLineStatus.OPEN));
            predicates.add(cb.greaterThan(root.get("outstandingQuantity"), 0));
            if (onlyReturnable) {
                predicates.add(cb.isTrue(root.get("stockLot").get("category").get("returnable")));
            }
            if (branchOfficeId != null) {
                predicates.add(cb.equal(root.get("transfer").get("branchOffice").get("id"), branchOfficeId));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("stockLot").get("category").get("id"), categoryId));
            }
            if (itemName != null && !itemName.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("stockLot").get("name")), contains(itemName), '\\'));
            }
            if (requestNumber != null && !requestNumber.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("transfer").get("requestNumber")), contains(requestNumber), '\\'));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transfer").get("transferDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transfer").get("transferDate"), toDate));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<TransferLine> result = transferLines.findAll(spec, pageable);
        List<TransferLineResponse> items = result.getContent().stream().map(TransferService::toLineResponse).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public TransferResponse create(TransferRequest request, HttpServletRequest httpRequest) {
        String reqNo = request.requestNumber().trim();
        if (reqNo.isEmpty()) {
            throw StockRules.invalid();
        }
        if (transfers.existsByRequestNumberIgnoreCase(reqNo)) {
            throw StockRules.conflict();
        }

        BranchOffice branchOffice = branchOffices.findById(request.branchOfficeId()).orElseThrow(StockRules::conflict);
        if (!branchOffice.isActive()) {
            throw StockRules.conflict();
        }

        Set<Long> seenLots = new HashSet<>();
        for (TransferLineRequest lineReq : request.lines()) {
            if (lineReq.stockLotId() == null || lineReq.quantity() < 1 || !seenLots.add(lineReq.stockLotId())) {
                throw StockRules.invalid();
            }
        }

        // Lock stock lots in deterministic ID order to avoid deadlocks
        List<TransferLineRequest> sortedLines = new ArrayList<>(request.lines());
        sortedLines.sort(Comparator.comparing(TransferLineRequest::stockLotId));

        Map<Long, StockLot> lockedLots = new HashMap<>();
        for (TransferLineRequest lineReq : sortedLines) {
            StockLot lot = lots.findByIdForUpdate(lineReq.stockLotId()).orElseThrow(StockRules::conflict);
            if (!lot.isActive()
                    || !lot.getCategory().isActive()
                    || !lot.getVendor().isActive()
                    || !lot.getUnit().isActive()) {
                throw StockRules.conflict();
            }
            if (lot.getOnHandQuantity() < lineReq.quantity()) {
                throw StockRules.conflict();
            }
            lockedLots.put(lot.getId(), lot);
        }

        AppUser actor = currentUser();
        LocalDateTime now = LocalDateTime.now();

        Transfer transfer = new Transfer();
        transfer.setRequestNumber(reqNo);
        transfer.setBranchOffice(branchOffice);
        transfer.setTransferDate(request.transferDate());
        transfer.setCreatedBy(actor);
        transfer.setCreatedAt(now);
        transfer.setUpdatedAt(now);
        try {
            transfer = transfers.saveAndFlush(transfer);
        } catch (DataIntegrityViolationException ex) {
            throw StockRules.conflict();
        }

        List<TransferLine> savedLines = new ArrayList<>();
        for (TransferLineRequest lineReq : request.lines()) {
            StockLot lot = lockedLots.get(lineReq.stockLotId());
            int qty = lineReq.quantity();
            lot.setOnHandQuantity(lot.getOnHandQuantity() - qty);
            lot.setUpdatedAt(now);
            lots.save(lot);

            TransferLine line = new TransferLine();
            line.setTransfer(transfer);
            line.setStockLot(lot);
            line.setQuantity(qty);
            line.setRate(lot.getRate());
            line.setOutstandingQuantity(qty);
            line.setStatus(TransferLineStatus.OPEN);
            savedLines.add(transferLines.save(line));

            StockMovement movement = new StockMovement();
            movement.setStockLot(lot);
            movement.setMovementType(MovementType.TRANSFER_OUT);
            movement.setQuantityDelta(-qty);
            movement.setRepairDelta(0);
            movement.setWrittenOffDelta(0);
            movement.setExemptDelta(0);
            movement.setDocumentType(DOCUMENT);
            movement.setDocumentId(transfer.getId());
            movement.setCreatedBy(actor);
            movement.setCreatedAt(now);
            movement.setNote("Transfer " + reqNo + " to " + branchOffice.getName());
            movements.save(movement);
        }

        audit.record("TRANSFER_CREATE", ENTITY, transfer.getId(),
                List.of("requestNumber", "branchOffice", "transferDate", "lines"), httpRequest);

        return toResponse(transfer, savedLines);
    }

    private AppUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return users.getReferenceById(Long.parseLong(jwt.getSubject()));
        }
        throw new IllegalStateException("authenticated user is unavailable");
    }

    private static PageRequest pageRequest(Integer page, Integer size, Sort sort) {
        int resolvedPage = page == null ? 0 : page;
        int resolvedSize = size == null ? DEFAULT_SIZE : size;
        if (resolvedPage < 0 || resolvedSize < 1 || resolvedSize > MAX_SIZE) {
            throw StockRules.invalid();
        }
        return PageRequest.of(resolvedPage, resolvedSize, sort);
    }

    private static String contains(String raw) {
        String escaped = raw.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static TransferResponse toResponse(Transfer transfer, List<TransferLine> lines) {
        return new TransferResponse(
                transfer.getId(),
                transfer.getRequestNumber(),
                transfer.getBranchOffice().getId(),
                transfer.getBranchOffice().getName(),
                transfer.getTransferDate(),
                transfer.getCreatedBy().getId(),
                transfer.getCreatedBy().getUsername(),
                transfer.getCreatedAt(),
                lines.stream().map(TransferService::toLineResponse).toList()
        );
    }

    static TransferLineResponse toLineResponse(TransferLine line) {
        Transfer transfer = line.getTransfer();
        StockLot lot = line.getStockLot();
        return new TransferLineResponse(
                line.getId(),
                transfer.getId(),
                transfer.getRequestNumber(),
                transfer.getTransferDate(),
                transfer.getBranchOffice().getId(),
                transfer.getBranchOffice().getName(),
                lot.getId(),
                lot.getName(),
                lot.getCategory().getId(),
                lot.getCategory().getName(),
                lot.getCategory().isReturnable(),
                lot.getUnit().getName(),
                line.getQuantity(),
                line.getRate(),
                line.getOutstandingQuantity(),
                line.getStatus()
        );
    }
}