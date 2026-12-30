package com.smartinventory.inventory.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.inventory.domain.ItemReturn;
import com.smartinventory.inventory.domain.ItemReturnLine;
import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.StockMovement;
import com.smartinventory.inventory.domain.Transfer;
import com.smartinventory.inventory.domain.TransferLine;
import com.smartinventory.inventory.domain.TransferLineStatus;
import com.smartinventory.inventory.repo.ItemReturnLineRepository;
import com.smartinventory.inventory.repo.ItemReturnRepository;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.StockMovementRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.inventory.web.ItemReturnLineRequest;
import com.smartinventory.inventory.web.ItemReturnLineResponse;
import com.smartinventory.inventory.web.ItemReturnRequest;
import com.smartinventory.inventory.web.ItemReturnResponse;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

@Service
@Transactional
public class ItemReturnService {

    private static final String ENTITY = "ITEM_RETURN";
    private static final String DOCUMENT = "ITEM_RETURN";
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;

    private final ItemReturnRepository returns;
    private final ItemReturnLineRepository returnLines;
    private final TransferLineRepository transferLines;
    private final StockLotRepository lots;
    private final StockMovementRepository movements;
    private final AppUserRepository users;
    private final AuditWriter audit;

    public ItemReturnService(
            ItemReturnRepository returns,
            ItemReturnLineRepository returnLines,
            TransferLineRepository transferLines,
            StockLotRepository lots,
            StockMovementRepository movements,
            AppUserRepository users,
            AuditWriter audit
    ) {
        this.returns = returns;
        this.returnLines = returnLines;
        this.transferLines = transferLines;
        this.lots = lots;
        this.movements = movements;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemReturnResponse> list(
            Integer page,
            Integer size,
            String returnNumber,
            Long branchOfficeId,
            ReturnCondition condition,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw StockRules.invalid();
        }
        PageRequest pageable = pageRequest(page, size, Sort.by(Sort.Order.desc("returnDate"), Sort.Order.desc("id")));
        Specification<ItemReturn> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (returnNumber != null && !returnNumber.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("returnNumber")), contains(returnNumber), '\\'));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("returnDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("returnDate"), toDate));
            }
            if (branchOfficeId != null || condition != null) {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<ItemReturnLine> lineRoot = sub.from(ItemReturnLine.class);
                List<Predicate> subPreds = new ArrayList<>();
                subPreds.add(cb.equal(lineRoot.get("itemReturn").get("id"), root.get("id")));
                if (branchOfficeId != null) {
                    subPreds.add(cb.equal(lineRoot.get("transferLine").get("transfer").get("branchOffice").get("id"), branchOfficeId));
                }
                if (condition != null) {
                    subPreds.add(cb.equal(lineRoot.get("condition"), condition));
                }
                sub.select(lineRoot.get("id")).where(subPreds.toArray(Predicate[]::new));
                predicates.add(cb.exists(sub));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<ItemReturn> result = returns.findAll(spec, pageable);
        List<Long> ids = result.getContent().stream().map(ItemReturn::getId).toList();
        Map<Long, List<ItemReturnLine>> linesByReturn = new HashMap<>();
        if (!ids.isEmpty()) {
            for (ItemReturnLine line : returnLines.findByItemReturn_IdInOrderByIdAsc(ids)) {
                linesByReturn.computeIfAbsent(line.getItemReturn().getId(), k -> new ArrayList<>()).add(line);
            }
        }
        List<ItemReturnResponse> items = result.getContent().stream()
                .map(r -> toResponse(r, linesByReturn.getOrDefault(r.getId(), List.of())))
                .toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ItemReturnResponse get(long id) {
        ItemReturn itemReturn = returns.findById(id).orElseThrow(StockRules::missing);
        List<ItemReturnLine> lines = returnLines.findByItemReturn_IdOrderByIdAsc(itemReturn.getId());
        return toResponse(itemReturn, lines);
    }

    /** Return lines matching the return list filters, ordered by return date desc, capped for export. */
    @Transactional(readOnly = true)
    public List<ItemReturnLine> findLinesForExport(
            String returnNumber,
            Long branchOfficeId,
            ReturnCondition condition,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw StockRules.invalid();
        }
        Specification<ItemReturnLine> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (returnNumber != null && !returnNumber.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("itemReturn").get("returnNumber")), contains(returnNumber), '\\'));
            }
            if (branchOfficeId != null) {
                predicates.add(cb.equal(root.get("transferLine").get("transfer").get("branchOffice").get("id"), branchOfficeId));
            }
            if (condition != null) {
                predicates.add(cb.equal(root.get("condition"), condition));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("itemReturn").get("returnDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("itemReturn").get("returnDate"), toDate));
            }
            return predicates.isEmpty() ? cb.conjunction() : cb.and(predicates.toArray(Predicate[]::new));
        };
        Sort sort = Sort.by(Sort.Order.desc("itemReturn.returnDate"), Sort.Order.desc("itemReturn.id"), Sort.Order.asc("id"));
        return returnLines.findAll(spec, PageRequest.of(0, 10_000, sort)).getContent();
    }

    public ItemReturnResponse create(ItemReturnRequest request, HttpServletRequest httpRequest) {
        String retNo = request.returnNumber().trim();
        if (retNo.isEmpty()) {
            throw StockRules.invalid();
        }
        if (returns.existsByReturnNumberIgnoreCase(retNo)) {
            throw StockRules.conflict();
        }

        Map<Long, Integer> totalByTransferLine = new HashMap<>();
        TreeSet<Long> transferLineIds = new TreeSet<>();
        for (ItemReturnLineRequest lineReq : request.lines()) {
            if (lineReq.transferLineId() == null || lineReq.quantity() < 1 || lineReq.condition() == null) {
                throw StockRules.invalid();
            }
            transferLineIds.add(lineReq.transferLineId());
            totalByTransferLine.merge(lineReq.transferLineId(), lineReq.quantity(), Integer::sum);
        }

        // Lock transfer lines in ascending ID order
        Map<Long, TransferLine> lockedTransferLines = new HashMap<>();
        TreeSet<Long> stockLotIds = new TreeSet<>();
        for (Long tlId : transferLineIds) {
            TransferLine tl = transferLines.findByIdForUpdate(tlId).orElseThrow(StockRules::conflict);
            if (tl.getStatus() != TransferLineStatus.OPEN || tl.getOutstandingQuantity() <= 0) {
                throw StockRules.conflict();
            }
            if (!tl.getStockLot().getCategory().isReturnable()) {
                throw StockRules.conflict();
            }
            int requested = totalByTransferLine.get(tlId);
            if (requested > tl.getOutstandingQuantity()) {
                throw StockRules.conflict();
            }
            lockedTransferLines.put(tlId, tl);
            stockLotIds.add(tl.getStockLot().getId());
        }

        // Lock stock lots in ascending ID order
        Map<Long, StockLot> lockedLots = new HashMap<>();
        for (Long lotId : stockLotIds) {
            StockLot lot = lots.findByIdForUpdate(lotId).orElseThrow(StockRules::conflict);
            lockedLots.put(lotId, lot);
        }

        AppUser actor = currentUser();
        LocalDateTime now = LocalDateTime.now();

        ItemReturn itemReturn = new ItemReturn();
        itemReturn.setReturnNumber(retNo);
        itemReturn.setReturnDate(request.returnDate());
        itemReturn.setCreatedBy(actor);
        itemReturn.setCreatedAt(now);
        itemReturn.setUpdatedAt(now);
        try {
            itemReturn = returns.saveAndFlush(itemReturn);
        } catch (DataIntegrityViolationException ex) {
            throw StockRules.conflict();
        }

        List<ItemReturnLine> savedLines = new ArrayList<>();
        for (ItemReturnLineRequest lineReq : request.lines()) {
            TransferLine tl = lockedTransferLines.get(lineReq.transferLineId());
            StockLot lot = lockedLots.get(tl.getStockLot().getId());
            int qty = lineReq.quantity();
            ReturnCondition condition = lineReq.condition();

            int newOutstanding = tl.getOutstandingQuantity() - qty;
            tl.setOutstandingQuantity(newOutstanding);
            if (newOutstanding == 0) {
                tl.setStatus(TransferLineStatus.CLOSED);
            }
            transferLines.save(tl);

            int qtyDelta = 0;
            int repairDelta = 0;
            int writtenOffDelta = 0;
            int exemptDelta = 0;
            MovementType movementType;
            switch (condition) {
                case GOOD -> {
                    lot.setOnHandQuantity(lot.getOnHandQuantity() + qty);
                    qtyDelta = qty;
                    movementType = MovementType.RETURN_GOOD;
                }
                case NEEDS_REPAIR -> {
                    lot.setRepairQuantity(lot.getRepairQuantity() + qty);
                    repairDelta = qty;
                    movementType = MovementType.RETURN_REPAIR;
                }
                case UNREPAIRABLE -> {
                    lot.setWrittenOffQuantity(lot.getWrittenOffQuantity() + qty);
                    writtenOffDelta = qty;
                    movementType = MovementType.WRITE_OFF;
                }
                case EXEMPTION -> {
                    lot.setExemptQuantity(lot.getExemptQuantity() + qty);
                    exemptDelta = qty;
                    movementType = MovementType.EXEMPTION;
                }
                default -> throw StockRules.invalid();
            }
            lot.setUpdatedAt(now);
            lots.save(lot);

            ItemReturnLine returnLine = new ItemReturnLine();
            returnLine.setItemReturn(itemReturn);
            returnLine.setTransferLine(tl);
            returnLine.setQuantity(qty);
            returnLine.setCondition(condition);
            savedLines.add(returnLines.save(returnLine));

            StockMovement movement = new StockMovement();
            movement.setStockLot(lot);
            movement.setMovementType(movementType);
            movement.setQuantityDelta(qtyDelta);
            movement.setRepairDelta(repairDelta);
            movement.setWrittenOffDelta(writtenOffDelta);
            movement.setExemptDelta(exemptDelta);
            movement.setDocumentType(DOCUMENT);
            movement.setDocumentId(itemReturn.getId());
            movement.setCreatedBy(actor);
            movement.setCreatedAt(now);
            movement.setNote("Return " + retNo + " (" + condition.name() + ") against " + tl.getTransfer().getRequestNumber());
            movements.save(movement);
        }

        audit.record("RETURN_CREATE", ENTITY, itemReturn.getId(),
                List.of("returnNumber", "returnDate", "lines"), httpRequest);

        return toResponse(itemReturn, savedLines);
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

    private static ItemReturnResponse toResponse(ItemReturn itemReturn, List<ItemReturnLine> lines) {
        return new ItemReturnResponse(
                itemReturn.getId(),
                itemReturn.getReturnNumber(),
                itemReturn.getReturnDate(),
                itemReturn.getCreatedBy().getId(),
                itemReturn.getCreatedBy().getUsername(),
                itemReturn.getCreatedAt(),
                lines.stream().map(ItemReturnService::toLineResponse).toList()
        );
    }

    private static ItemReturnLineResponse toLineResponse(ItemReturnLine line) {
        TransferLine tl = line.getTransferLine();
        Transfer transfer = tl.getTransfer();
        StockLot lot = tl.getStockLot();
        return new ItemReturnLineResponse(
                line.getId(),
                tl.getId(),
                transfer.getId(),
                transfer.getRequestNumber(),
                transfer.getBranchOffice().getId(),
                transfer.getBranchOffice().getName(),
                lot.getId(),
                lot.getName(),
                lot.getCategory().getName(),
                lot.getUnit().getName(),
                line.getQuantity(),
                line.getCondition()
        );
    }
}