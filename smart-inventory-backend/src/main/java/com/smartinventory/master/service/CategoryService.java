package com.smartinventory.master.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.master.domain.Category;
import com.smartinventory.master.domain.CategoryAttribute;
import com.smartinventory.master.repo.CategoryAttributeRepository;
import com.smartinventory.master.repo.CategoryRepository;
import com.smartinventory.master.web.CategoryRequest;
import com.smartinventory.master.web.CategoryResponse;
import com.smartinventory.master.web.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class CategoryService {

    private static final String ENTITY = "CATEGORY";

    private final CategoryRepository categories;
    private final CategoryAttributeRepository attributes;
    private final StockLotRepository stockLots;
    private final TransferLineRepository transferLines;
    private final AuditWriter audit;

    public CategoryService(
            CategoryRepository categories,
            CategoryAttributeRepository attributes,
            StockLotRepository stockLots,
            TransferLineRepository transferLines,
            AuditWriter audit
    ) {
        this.categories = categories;
        this.attributes = attributes;
        this.stockLots = stockLots;
        this.transferLines = transferLines;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<CategoryResponse> list(Integer page, Integer size, String sort, Boolean active) {
        PageRequest request = PageRequests.parse(page, size, sort, active);
        Page<Category> result = categories.findByActive(PageRequests.activeOnly(active), request);
        Map<Long, List<String>> labels = labelsFor(result.getContent());
        List<CategoryResponse> content = new ArrayList<>();
        for (Category category : result.getContent()) {
            content.add(response(category, labels.getOrDefault(category.getId(), List.of())));
        }
        return new PageResponse<>(content, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public CategoryResponse get(long id) {
        Category category = categories.findById(id).orElseThrow(MasterRules::missing);
        return response(category, labels(category.getId()));
    }

    public CategoryResponse create(CategoryRequest request, HttpServletRequest http) {
        String name = MasterRules.requiredName(request.name());
        boolean returnable = request.returnable();
        List<String> labels = AttributeLabels.normalize(request.attributes());
        if (categories.existsByNameAndActiveTrue(name)) {
            throw MasterRules.conflict();
        }
        LocalDateTime now = LocalDateTime.now();
        Category category = new Category();
        category.setName(name);
        category.setReturnable(returnable);
        category.setLowStockThreshold(request.lowStockThreshold() == null ? 0 : request.lowStockThreshold());
        category.setActive(true);
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        save(category);
        replaceAttributes(category, labels);
        audit.record("MASTER_CREATED", ENTITY, category.getId(), List.of("name", "returnable", "attributes", "lowStockThreshold"), http);
        return response(category, labels);
    }

    public CategoryResponse update(long id, CategoryRequest request, HttpServletRequest http) {
        Category category = categories.findById(id).orElseThrow(MasterRules::missing);
        if (!category.isActive()) {
            throw MasterRules.conflict();
        }
        String name = MasterRules.requiredName(request.name());
        boolean returnable = request.returnable();
        List<String> labels = AttributeLabels.normalize(request.attributes());
        List<String> currentLabels = labels(category.getId());
        boolean attributesChanged = !currentLabels.equals(labels);
        if (attributesChanged && stockLots.countByCategory_Id(id) > 0) {
            throw MasterRules.conflict();
        }
        List<String> changed = new ArrayList<>();
        if (!category.getName().equals(name)) {
            if (categories.existsByNameAndActiveTrueAndIdNot(name, id)) {
                throw MasterRules.conflict();
            }
            category.setName(name);
            changed.add("name");
        }
        if (category.isReturnable() != returnable) {
            if (transferLines.existsByStockLot_Category_Id(id)) {
                throw MasterRules.conflict();
            }
            category.setReturnable(returnable);
            changed.add("returnable");
        }
        if (request.lowStockThreshold() != null && request.lowStockThreshold() != category.getLowStockThreshold()) {
            category.setLowStockThreshold(request.lowStockThreshold());
            changed.add("lowStockThreshold");
        }
        if (attributesChanged) {
            replaceAttributes(category, labels);
            changed.add("attributes");
        }
        if (!changed.isEmpty()) {
            category.setUpdatedAt(LocalDateTime.now());
            save(category);
        }
        audit.record("MASTER_UPDATED", ENTITY, category.getId(), changed, http);
        return response(category, labels);
    }

    public CategoryResponse deactivate(long id, HttpServletRequest http) {
        Category category = categories.findById(id).orElseThrow(MasterRules::missing);
        if (!category.isActive()) {
            throw MasterRules.conflict();
        }
        category.setActive(false);
        category.setUpdatedAt(LocalDateTime.now());
        save(category);
        audit.record("MASTER_DEACTIVATED", ENTITY, category.getId(), List.of("active"), http);
        return response(category, labels(category.getId()));
    }

    public CategoryResponse activate(long id, HttpServletRequest http) {
        Category category = categories.findById(id).orElseThrow(MasterRules::missing);
        if (category.isActive()) {
            throw MasterRules.conflict();
        }
        if (categories.existsByNameAndActiveTrue(category.getName())) {
            throw MasterRules.conflict();
        }
        category.setActive(true);
        category.setUpdatedAt(LocalDateTime.now());
        save(category);
        audit.record("MASTER_ACTIVATED", ENTITY, category.getId(), List.of("active"), http);
        return response(category, labels(category.getId()));
    }

    private void replaceAttributes(Category category, List<String> labels) {
        List<CategoryAttribute> existing = attributes.findByCategory_IdOrderByPositionAsc(category.getId());
        if (!existing.isEmpty()) {
            attributes.deleteAll(existing);
            attributes.flush();
        }
        int position = 1;
        for (String label : labels) {
            CategoryAttribute attribute = new CategoryAttribute();
            attribute.setCategory(category);
            attribute.setPosition(position++);
            attribute.setLabel(label);
            attributes.save(attribute);
        }
    }

    private List<String> labels(long categoryId) {
        return attributes.findByCategory_IdOrderByPositionAsc(categoryId).stream()
                .map(CategoryAttribute::getLabel)
                .toList();
    }

    private Map<Long, List<String>> labelsFor(List<Category> page) {
        Map<Long, List<String>> grouped = new LinkedHashMap<>();
        if (page.isEmpty()) {
            return grouped;
        }
        List<Long> ids = page.stream().map(Category::getId).toList();
        for (CategoryAttribute attribute : attributes.findByCategory_IdInOrderByPositionAsc(ids)) {
            grouped.computeIfAbsent(attribute.getCategory().getId(), ignored -> new ArrayList<>()).add(attribute.getLabel());
        }
        return grouped;
    }

    private void save(Category category) {
        try {
            categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            throw MasterRules.conflict();
        }
    }

    private static CategoryResponse response(Category category, List<String> labels) {
        return new CategoryResponse(category.getId(), category.getName(), category.isReturnable(), category.isActive(), labels, category.getLowStockThreshold());
    }
}
