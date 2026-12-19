package com.smartinventory.inventory.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.StockLotAttribute;
import com.smartinventory.inventory.domain.StockMovement;
import com.smartinventory.inventory.repo.StockLotAttributeRepository;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.StockMovementRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.inventory.web.AttributeValueRequest;
import com.smartinventory.inventory.web.AttributeValueResponse;
import com.smartinventory.inventory.web.StockLotRequest;
import com.smartinventory.inventory.web.StockLotResponse;
import com.smartinventory.master.domain.Category;
import com.smartinventory.master.domain.CategoryAttribute;
import com.smartinventory.master.domain.Unit;
import com.smartinventory.master.domain.Vendor;
import com.smartinventory.master.repo.CategoryAttributeRepository;
import com.smartinventory.master.repo.CategoryRepository;
import com.smartinventory.master.repo.UnitRepository;
import com.smartinventory.master.repo.VendorRepository;
import com.smartinventory.master.web.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
@Transactional
public class StockLotService {

    private static final String ENTITY = "STOCK_LOT";
    private static final String DOCUMENT = "STOCK_LOT";
    private static final int YEAR_MIN = 1;
    private static final int YEAR_MAX = 9999;
    private static final EnumSet<MovementType> CONDITION_TYPES = EnumSet.of(
            MovementType.RETURN_REPAIR, MovementType.WRITE_OFF, MovementType.EXEMPTION);

    private final StockLotRepository lots;
    private final StockLotAttributeRepository lotAttributes;
    private final StockMovementRepository movements;
    private final TransferLineRepository transferLines;
    private final CategoryRepository categories;
    private final CategoryAttributeRepository categoryAttributes;
    private final VendorRepository vendors;
    private final UnitRepository units;
    private final AppUserRepository users;
    private final AuditWriter audit;

    public StockLotService(
            StockLotRepository lots,
            StockLotAttributeRepository lotAttributes,
            StockMovementRepository movements,
            TransferLineRepository transferLines,
            CategoryRepository categories,
            CategoryAttributeRepository categoryAttributes,
            VendorRepository vendors,
            UnitRepository units,
            AppUserRepository users,
            AuditWriter audit
    ) {
        this.lots = lots;
        this.lotAttributes = lotAttributes;
        this.movements = movements;
        this.transferLines = transferLines;
        this.categories = categories;
        this.categoryAttributes = categoryAttributes;
        this.vendors = vendors;
        this.units = units;
        this.users = users;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<StockLotResponse> list(
            Integer page,
            Integer size,
            String sort,
            String name,
            Long categoryId,
            Long vendorId,
            Integer year,
            LocalDate purchaseFrom,
            LocalDate purchaseTo,
            String rackNo,
            Boolean available
    ) {
        if (year != null && (year < YEAR_MIN || year > YEAR_MAX)) {
            throw StockRules.invalid();
        }
        if (purchaseFrom != null && purchaseTo != null && purchaseFrom.isAfter(purchaseTo)) {
            throw StockRules.invalid();
        }
        PageRequest request = StockPageRequests.parse(page, size, sort);
        StockLotFilter filter = new StockLotFilter(name, categoryId, vendorId, year, purchaseFrom, purchaseTo, rackNo, available);
        Page<StockLot> result = lots.findAll(StockLotSpecifications.matching(filter), request);
        return new PageResponse<>(
                responses(result.getContent()),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public StockLotResponse get(long id) {
        StockLot lot = lots.findById(id).orElseThrow(StockRules::missing);
        return response(lot, values(lot.getId()), labels(lot.getCategory().getId()));
    }

    public StockLotResponse create(StockLotRequest request, HttpServletRequest http) {
        Normalized normalized = normalize(request, true);
        Category category = requireActiveCategory(normalized.categoryId());
        List<StoredAttribute> attributes = normalizeAttributes(category, request.attributes());
        Vendor vendor = requireActiveVendor(normalized.vendorId());
        Unit unit = requireActiveUnit(normalized.unitId());
        LocalDateTime now = LocalDateTime.now();
        StockLot lot = new StockLot();
        lot.setCategory(category);
        lot.setVendor(vendor);
        lot.setUnit(unit);
        lot.setName(normalized.name());
        lot.setPurchaseOrderNo(normalized.purchaseOrderNo());
        lot.setPurchaseDate(normalized.purchaseDate());
        lot.setRackNo(normalized.rackNo());
        lot.setPartsNumber(normalized.partsNumber());
        lot.setSerialNumber(normalized.serialNumber());
        lot.setRate(normalized.rate());
        lot.setOriginalQuantity(normalized.quantity());
        lot.setOnHandQuantity(normalized.quantity());
        lot.setRepairQuantity(0);
        lot.setWrittenOffQuantity(0);
        lot.setExemptQuantity(0);
        lot.setActive(true);
        lot.setCreatedAt(now);
        lot.setUpdatedAt(now);
        save(lot);
        replaceAttributes(lot, attributes);
        movement(lot, MovementType.RECEIPT, normalized.quantity(), now);
        audit.record("STOCK_LOT_CREATED", ENTITY, lot.getId(), createdFields(normalized), http);
        return response(lot, attributes, labels(category.getId()));
    }

    public StockLotResponse update(long id, StockLotRequest request, HttpServletRequest http) {
        StockLot lot = lots.findById(id).orElseThrow(StockRules::missing);
        Normalized normalized = normalize(request, false);
        if (!lot.getCategory().getId().equals(normalized.categoryId())) {
            throw StockRules.conflict();
        }
        List<StoredAttribute> currentAttributes = values(lot.getId());
        List<StoredAttribute> requestedAttributes = normalizeAttributes(lot.getCategory(), request.attributes());
        boolean transferred = transferred(lot.getId());
        boolean quantityChanged = normalized.quantity() != lot.getOnHandQuantity();
        boolean vendorChanged = !lot.getVendor().getId().equals(normalized.vendorId());
        boolean unitChanged = !lot.getUnit().getId().equals(normalized.unitId());
        boolean orderChanged = !lot.getPurchaseOrderNo().equals(normalized.purchaseOrderNo());
        boolean dateChanged = !lot.getPurchaseDate().equals(normalized.purchaseDate());
        boolean rateChanged = lot.getRate().compareTo(normalized.rate()) != 0;
        boolean attributesChanged = !currentAttributes.equals(requestedAttributes);
        if (transferred && (vendorChanged || unitChanged || orderChanged || dateChanged || rateChanged || quantityChanged || attributesChanged)) {
            throw StockRules.conflict();
        }
        if (quantityChanged && conditionLocked(lot)) {
            throw StockRules.conflict();
        }
        Vendor vendor = vendorChanged ? requireActiveVendor(normalized.vendorId()) : lot.getVendor();
        Unit unit = unitChanged ? requireActiveUnit(normalized.unitId()) : lot.getUnit();
        List<String> changed = new ArrayList<>();
        if (!lot.getName().equals(normalized.name())) {
            lot.setName(normalized.name());
            changed.add("name");
        }
        if (orderChanged) {
            lot.setPurchaseOrderNo(normalized.purchaseOrderNo());
            changed.add("purchaseOrderNo");
        }
        if (dateChanged) {
            lot.setPurchaseDate(normalized.purchaseDate());
            changed.add("purchaseDate");
        }
        if (rateChanged) {
            lot.setRate(normalized.rate());
            changed.add("rate");
        }
        if (!Objects.equals(lot.getRackNo(), normalized.rackNo())) {
            lot.setRackNo(normalized.rackNo());
            changed.add("rackNo");
        }
        if (!Objects.equals(lot.getPartsNumber(), normalized.partsNumber())) {
            lot.setPartsNumber(normalized.partsNumber());
            changed.add("partsNumber");
        }
        if (!Objects.equals(lot.getSerialNumber(), normalized.serialNumber())) {
            lot.setSerialNumber(normalized.serialNumber());
            changed.add("serialNumber");
        }
        if (vendorChanged) {
            lot.setVendor(vendor);
            changed.add("vendor");
        }
        if (unitChanged) {
            lot.setUnit(unit);
            changed.add("unit");
        }
        if (attributesChanged) {
            replaceAttributes(lot, requestedAttributes);
            changed.add("attributes");
        }
        if (quantityChanged) {
            int delta = normalized.quantity() - lot.getOnHandQuantity();
            lot.setOnHandQuantity(normalized.quantity());
            movement(lot, MovementType.ADJUSTMENT, delta, LocalDateTime.now());
            changed.add("quantity");
        }
        if (!changed.isEmpty()) {
            lot.setUpdatedAt(LocalDateTime.now());
            save(lot);
        }
        audit.record("STOCK_LOT_UPDATED", ENTITY, lot.getId(), changed, http);
        return response(lot, requestedAttributes, labels(lot.getCategory().getId()));
    }

    private Normalized normalize(StockLotRequest request, boolean creating) {
        String name = required(request.name(), 200);
        String purchaseOrderNo = required(request.purchaseOrderNo(), 64);
        if (request.purchaseDate() == null || request.purchaseDate().isAfter(LocalDate.now())) {
            throw StockRules.invalid();
        }
        if (request.quantity() == null || request.quantity() < 0 || (creating && request.quantity() < 1)) {
            throw StockRules.invalid();
        }
        if (request.categoryId() == null || request.vendorId() == null || request.unitId() == null) {
            throw StockRules.invalid();
        }
        return new Normalized(
                name,
                request.categoryId(),
                request.vendorId(),
                request.unitId(),
                purchaseOrderNo,
                request.purchaseDate(),
                request.quantity(),
                rate(request.rate()),
                rack(request.rackNo()),
                optional(request.partsNumber()),
                optional(request.serialNumber())
        );
    }

    private List<StoredAttribute> normalizeAttributes(Category category, List<AttributeValueRequest> requested) {
        if (requested == null) {
            throw StockRules.invalid();
        }
        List<CategoryAttribute> labels = categoryAttributes.findByCategory_IdOrderByPositionAsc(category.getId());
        Map<Integer, String> values = new LinkedHashMap<>();
        for (AttributeValueRequest item : requested) {
            if (item == null || item.position() == null || item.value() == null) {
                throw StockRules.invalid();
            }
            String value = item.value().trim();
            if (value.length() > 255 || values.put(item.position(), value) != null) {
                throw StockRules.invalid();
            }
        }
        if (values.size() != labels.size()) {
            throw StockRules.invalid();
        }
        List<StoredAttribute> ordered = new ArrayList<>();
        int expected = 1;
        for (CategoryAttribute label : labels) {
            if (label.getPosition() != expected || !values.containsKey(expected)) {
                throw StockRules.invalid();
            }
            ordered.add(new StoredAttribute(expected, values.get(expected)));
            expected++;
        }
        return List.copyOf(ordered);
    }

    private Category requireActiveCategory(long id) {
        Category category = categories.findById(id).orElseThrow(StockRules::missing);
        if (!category.isActive()) {
            throw StockRules.conflict();
        }
        return category;
    }

    private Vendor requireActiveVendor(long id) {
        Vendor vendor = vendors.findById(id).orElseThrow(StockRules::missing);
        if (!vendor.isActive()) {
            throw StockRules.conflict();
        }
        return vendor;
    }

    private Unit requireActiveUnit(long id) {
        Unit unit = units.findById(id).orElseThrow(StockRules::missing);
        if (!unit.isActive()) {
            throw StockRules.conflict();
        }
        return unit;
    }

    private boolean transferred(long lotId) {
        return transferLines.existsByStockLot_Id(lotId)
                || movements.existsByStockLot_IdAndMovementType(lotId, MovementType.TRANSFER_OUT);
    }

    private boolean conditionLocked(StockLot lot) {
        return lot.getRepairQuantity() != 0
                || lot.getWrittenOffQuantity() != 0
                || lot.getExemptQuantity() != 0
                || movements.countConditionActivity(lot.getId(), CONDITION_TYPES) > 0;
    }

    private void replaceAttributes(StockLot lot, List<StoredAttribute> values) {
        List<StockLotAttribute> existing = lotAttributes.findByStockLot_IdOrderByPositionAsc(lot.getId());
        if (!existing.isEmpty()) {
            lotAttributes.deleteAll(existing);
            lotAttributes.flush();
        }
        for (StoredAttribute value : values) {
            StockLotAttribute attribute = new StockLotAttribute();
            attribute.setStockLot(lot);
            attribute.setPosition(value.position());
            attribute.setAttributeValue(value.value());
            lotAttributes.save(attribute);
        }
    }

    private void movement(StockLot lot, MovementType type, int quantityDelta, LocalDateTime createdAt) {
        StockMovement movement = new StockMovement();
        movement.setStockLot(lot);
        movement.setMovementType(type);
        movement.setQuantityDelta(quantityDelta);
        movement.setRepairDelta(0);
        movement.setWrittenOffDelta(0);
        movement.setExemptDelta(0);
        movement.setDocumentType(DOCUMENT);
        movement.setDocumentId(lot.getId());
        movement.setCreatedBy(users.getReferenceById(actorId()));
        movement.setCreatedAt(createdAt);
        movement.setNote(null);
        try {
            movements.saveAndFlush(movement);
        } catch (DataIntegrityViolationException ex) {
            throw StockRules.conflict();
        }
    }

    private long actorId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return Long.parseLong(jwt.getSubject());
        }
        throw new IllegalStateException("stock movement actor is unavailable");
    }

    private void save(StockLot lot) {
        try {
            lots.saveAndFlush(lot);
        } catch (DataIntegrityViolationException ex) {
            throw StockRules.conflict();
        }
    }

    private List<StockLotResponse> responses(List<StockLot> page) {
        if (page.isEmpty()) {
            return List.of();
        }
        List<Long> lotIds = page.stream().map(StockLot::getId).toList();
        List<Long> categoryIds = page.stream().map(lot -> lot.getCategory().getId()).distinct().toList();
        Map<Long, List<StoredAttribute>> grouped = new LinkedHashMap<>();
        for (StockLotAttribute attribute : lotAttributes.findByStockLot_IdInOrderByPositionAsc(lotIds)) {
            grouped.computeIfAbsent(attribute.getStockLot().getId(), ignored -> new ArrayList<>())
                    .add(new StoredAttribute(attribute.getPosition(), attribute.getAttributeValue()));
        }
        Map<Long, Map<Integer, String>> labelGroups = new LinkedHashMap<>();
        for (CategoryAttribute attribute : categoryAttributes.findByCategory_IdInOrderByPositionAsc(categoryIds)) {
            labelGroups.computeIfAbsent(attribute.getCategory().getId(), ignored -> new LinkedHashMap<>())
                    .put(attribute.getPosition(), attribute.getLabel());
        }
        List<StockLotResponse> content = new ArrayList<>();
        for (StockLot lot : page) {
            content.add(response(
                    lot,
                    grouped.getOrDefault(lot.getId(), List.of()),
                    labelGroups.getOrDefault(lot.getCategory().getId(), Map.of())
            ));
        }
        return content;
    }

    private List<StoredAttribute> values(long lotId) {
        return lotAttributes.findByStockLot_IdOrderByPositionAsc(lotId).stream()
                .map(attribute -> new StoredAttribute(attribute.getPosition(), attribute.getAttributeValue()))
                .toList();
    }

    private Map<Integer, String> labels(long categoryId) {
        Map<Integer, String> labels = new LinkedHashMap<>();
        for (CategoryAttribute attribute : categoryAttributes.findByCategory_IdOrderByPositionAsc(categoryId)) {
            labels.put(attribute.getPosition(), attribute.getLabel());
        }
        return labels;
    }

    private static StockLotResponse response(StockLot lot, List<StoredAttribute> attributes, Map<Integer, String> labels) {
        List<AttributeValueResponse> values = new ArrayList<>();
        for (StoredAttribute attribute : attributes) {
            values.add(new AttributeValueResponse(attribute.position(), labels.get(attribute.position()), attribute.value()));
        }
        return new StockLotResponse(
                lot.getId(),
                lot.getName(),
                lot.getCategory().getId(),
                lot.getCategory().getName(),
                lot.getVendor().getId(),
                lot.getVendor().getName(),
                lot.getUnit().getId(),
                lot.getUnit().getName(),
                lot.getPurchaseOrderNo(),
                lot.getPurchaseDate(),
                lot.getRackNo(),
                lot.getPartsNumber(),
                lot.getSerialNumber(),
                lot.getRate(),
                lot.getOriginalQuantity(),
                lot.getOnHandQuantity(),
                lot.getRepairQuantity(),
                lot.getWrittenOffQuantity(),
                lot.getExemptQuantity(),
                lot.isActive(),
                List.copyOf(values)
        );
    }

    private static List<String> createdFields(Normalized normalized) {
        List<String> fields = new ArrayList<>();
        fields.add("name");
        fields.add("category");
        fields.add("vendor");
        fields.add("unit");
        fields.add("purchaseOrderNo");
        fields.add("purchaseDate");
        fields.add("rate");
        fields.add("quantity");
        fields.add("attributes");
        if (normalized.rackNo() != null) {
            fields.add("rackNo");
        }
        if (normalized.partsNumber() != null) {
            fields.add("partsNumber");
        }
        if (normalized.serialNumber() != null) {
            fields.add("serialNumber");
        }
        fields.add("active");
        return fields;
    }

    private static String required(String raw, int maxLength) {
        if (raw == null) {
            throw StockRules.invalid();
        }
        String value = raw.trim();
        if (value.isEmpty() || value.length() > maxLength) {
            throw StockRules.invalid();
        }
        return value;
    }

    private static String optional(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 64) {
            throw StockRules.invalid();
        }
        return value;
    }

    private static String rack(String raw) {
        String value = optional(raw);
        if (value == null) {
            return null;
        }
        String upper = value.toUpperCase(Locale.ROOT);
        if (upper.length() > 64) {
            throw StockRules.invalid();
        }
        return upper;
    }

    private static BigDecimal rate(BigDecimal raw) {
        if (raw == null || raw.signum() < 0) {
            throw StockRules.invalid();
        }
        BigDecimal scaled;
        try {
            scaled = raw.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw StockRules.invalid();
        }
        if (scaled.precision() - scaled.scale() > 12) {
            throw StockRules.invalid();
        }
        return scaled;
    }

    private record Normalized(
            String name,
            long categoryId,
            long vendorId,
            long unitId,
            String purchaseOrderNo,
            LocalDate purchaseDate,
            int quantity,
            BigDecimal rate,
            String rackNo,
            String partsNumber,
            String serialNumber
    ) {
    }

    private record StoredAttribute(int position, String value) {
    }
}
