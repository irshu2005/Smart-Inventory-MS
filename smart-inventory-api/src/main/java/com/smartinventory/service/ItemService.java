package com.smartinventory.service;

import com.smartinventory.dto.request.ItemRequest;
import com.smartinventory.dto.response.ItemResponse;
import com.smartinventory.dto.response.Mappers;
import com.smartinventory.entity.Item;
import com.smartinventory.entity.Specification;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.ItemRepository;
import com.smartinventory.util.ValidationSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ItemService {

    private final ItemRepository itemRepository;
    private final CategoryService categoryService;
    private final VendorService vendorService;
    private final UnitService unitService;

    public ItemService(ItemRepository itemRepository,
                       CategoryService categoryService,
                       VendorService vendorService,
                       UnitService unitService) {
        this.itemRepository = itemRepository;
        this.categoryService = categoryService;
        this.vendorService = vendorService;
        this.unitService = unitService;
    }

    public List<ItemResponse> findAddedItems() {
        return itemRepository.findAddedItems(Item.ADD_TYPE_NEW_ENTRY, Item.ACCOUNT_TRANSFERRED_TO_NEW).stream()
                .map(Mappers::toItem)
                .toList();
    }

    public ItemResponse findById(Integer id) {
        return Mappers.toItem(getActive(id));
    }

    public List<ItemResponse> searchStock(String name, Integer categoryId, Integer vendorId, String rackNo,
                                          Date fromDate, Date toDate, List<String> specs) {
        List<String> safe = padSpecs(specs);
        return itemRepository.searchStock(
                        ValidationSupport.blankToNull(name),
                        zeroToNull(categoryId),
                        zeroToNull(vendorId),
                        ValidationSupport.blankToNull(rackNo),
                        fromDate,
                        toDate,
                        ValidationSupport.blankToNull(safe.get(0)),
                        ValidationSupport.blankToNull(safe.get(1)),
                        ValidationSupport.blankToNull(safe.get(2)),
                        ValidationSupport.blankToNull(safe.get(3)),
                        ValidationSupport.blankToNull(safe.get(4)),
                        ValidationSupport.blankToNull(safe.get(5)),
                        ValidationSupport.blankToNull(safe.get(6)),
                        ValidationSupport.blankToNull(safe.get(7)),
                        ValidationSupport.blankToNull(safe.get(8)),
                        ValidationSupport.blankToNull(safe.get(9)),
                        Item.ACCOUNT_TRANSFERRED_TO_NEW)
                .stream()
                .map(Mappers::toItem)
                .toList();
    }

    @Transactional
    public ItemResponse create(ItemRequest request) {
        Item item = new Item();
        apply(item, request);
        item.setStatusFlag(1);
        item.setAddedDate(new Date());
        item.setAddedType(Item.ADD_TYPE_NEW_ENTRY);
        item.setCurrentFiscalYear(Calendar.getInstance().get(Calendar.YEAR));
        return Mappers.toItem(itemRepository.save(item));
    }

    @Transactional
    public ItemResponse update(Integer id, ItemRequest request) {
        Item item = getActive(id);
        apply(item, request);
        item.setLastModifiedDate(new Date());
        item.setCurrentFiscalYear(Calendar.getInstance().get(Calendar.YEAR));
        return Mappers.toItem(itemRepository.save(item));
    }

    @Transactional
    public void delete(Integer id) {
        Item item = getActive(id);
        item.setStatusFlag(0);
        item.setLastModifiedDate(new Date());
        itemRepository.save(item);
    }

    public Item getActive(Integer id) {
        return itemRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Item not found"));
    }

    private void apply(Item item, ItemRequest request) {
        item.setPurchaseOrderNo(trim(request.getPurchaseOrderNo()));
        item.setName(request.getName().trim());
        item.setRackNo(request.getRackNo() == null ? null : request.getRackNo().trim().toUpperCase());
        item.setRate(request.getRate() == null ? BigDecimal.ZERO : request.getRate());
        item.setPartsNumber(trim(request.getPartsNumber()));
        item.setOriginalQuantity(request.getQuantity());
        item.setQuantity(request.getQuantity());
        item.setSerialNumber(trim(request.getSerialNumber()));
        item.setPurchaseDate(request.getPurchaseDate());
        item.setCategory(categoryService.getActive(request.getCategoryId()));
        item.setVendor(vendorService.getActive(request.getVendorId()));
        if (request.getUnitId() != null && request.getUnitId() > 0) {
            item.setUnitsString(unitService.getActive(request.getUnitId()));
        }
        Specification spec = item.getSpecification();
        if (spec == null) {
            spec = new Specification();
            spec.setStatusFlag(1);
            spec.setActiveStatus(1);
            item.setSpecification(spec);
        }
        spec.setSpecification1(trim(request.getSpecification1()));
        spec.setSpecification2(trim(request.getSpecification2()));
        spec.setSpecification3(trim(request.getSpecification3()));
        spec.setSpecification4(trim(request.getSpecification4()));
        spec.setSpecification5(trim(request.getSpecification5()));
        spec.setSpecification6(trim(request.getSpecification6()));
        spec.setSpecification7(trim(request.getSpecification7()));
        spec.setSpecification8(trim(request.getSpecification8()));
        spec.setSpecification9(trim(request.getSpecification9()));
        spec.setSpecification10(trim(request.getSpecification10()));
        spec.setLastModifiedDate(new Date());
    }

    private List<String> padSpecs(List<String> specs) {
        String[] values = new String[10];
        if (specs != null) {
            for (int i = 0; i < Math.min(specs.size(), 10); i++) {
                values[i] = specs.get(i);
            }
        }
        return Arrays.asList(values);
    }

    private Integer zeroToNull(Integer value) {
        return value == null || value <= 0 ? null : value;
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
