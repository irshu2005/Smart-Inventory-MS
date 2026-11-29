package com.smartinventory.master.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

final class PageRequests {

    static final int DEFAULT_PAGE = 0;
    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    static PageRequest parse(Integer page, Integer size, String sort, Boolean active) {
        int pageNumber = page == null ? DEFAULT_PAGE : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw MasterRules.invalid();
        }
        String field = "name";
        boolean ascending = true;
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            if (parts.length > 2) {
                throw MasterRules.invalid();
            }
            field = parts[0].trim();
            if (!"name".equals(field) && !"id".equals(field)) {
                throw MasterRules.invalid();
            }
            if (parts.length == 2) {
                String direction = parts[1].trim();
                if ("asc".equalsIgnoreCase(direction)) {
                    ascending = true;
                } else if ("desc".equalsIgnoreCase(direction)) {
                    ascending = false;
                } else {
                    throw MasterRules.invalid();
                }
            }
        }
        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(pageNumber, pageSize, Sort.by(direction, field));
    }

    static boolean activeOnly(Boolean active) {
        return active == null || active;
    }
}
