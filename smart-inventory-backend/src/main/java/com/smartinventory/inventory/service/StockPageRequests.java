package com.smartinventory.inventory.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

final class StockPageRequests {

    static final int DEFAULT_PAGE = 0;
    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private StockPageRequests() {
    }

    static PageRequest parse(Integer page, Integer size, String sort) {
        int pageNumber = page == null ? DEFAULT_PAGE : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw StockRules.invalid();
        }
        String field = "purchaseDate";
        boolean ascending = false;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            if (parts.length > 2) {
                throw StockRules.invalid();
            }
            field = parts[0].trim();
            if (!"name".equals(field) && !"id".equals(field) && !"purchaseDate".equals(field)) {
                throw StockRules.invalid();
            }
            ascending = true;
            if (parts.length == 2) {
                String direction = parts[1].trim();
                if ("asc".equalsIgnoreCase(direction)) {
                    ascending = true;
                } else if ("desc".equalsIgnoreCase(direction)) {
                    ascending = false;
                } else {
                    throw StockRules.invalid();
                }
            }
        }
        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort ordering = Sort.by(direction, field);
        if (!"id".equals(field)) {
            ordering = ordering.and(Sort.by(direction, "id"));
        }
        return PageRequest.of(pageNumber, pageSize, ordering);
    }
}
