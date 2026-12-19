package com.smartinventory.controller;

import com.smartinventory.dto.request.ItemRequest;
import com.smartinventory.dto.response.ItemResponse;
import com.smartinventory.service.ItemService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;
import java.util.List;

@RestController
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    @GetMapping("/api/items")
    public List<ItemResponse> findAddedItems() {
        return itemService.findAddedItems();
    }

    @GetMapping("/api/items/{id}")
    public ItemResponse findById(@PathVariable Integer id) {
        return itemService.findById(id);
    }

    @PostMapping("/api/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse create(@Valid @RequestBody ItemRequest request) {
        return itemService.create(request);
    }

    @PutMapping("/api/items/{id}")
    public ItemResponse update(@PathVariable Integer id, @Valid @RequestBody ItemRequest request) {
        return itemService.update(id, request);
    }

    @DeleteMapping("/api/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        itemService.delete(id);
    }

    @GetMapping("/api/stock")
    public List<ItemResponse> searchStock(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) Integer vendorId,
            @RequestParam(required = false) String rackNo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date toDate,
            @RequestParam(required = false) String spec1,
            @RequestParam(required = false) String spec2,
            @RequestParam(required = false) String spec3,
            @RequestParam(required = false) String spec4,
            @RequestParam(required = false) String spec5,
            @RequestParam(required = false) String spec6,
            @RequestParam(required = false) String spec7,
            @RequestParam(required = false) String spec8,
            @RequestParam(required = false) String spec9,
            @RequestParam(required = false) String spec10) {
        return itemService.searchStock(name, categoryId, vendorId, rackNo, fromDate, toDate,
                java.util.Arrays.asList(spec1, spec2, spec3, spec4, spec5, spec6, spec7, spec8, spec9, spec10));
    }
}
