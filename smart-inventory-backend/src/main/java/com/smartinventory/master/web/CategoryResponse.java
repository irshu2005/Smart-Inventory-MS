package com.smartinventory.master.web;

import java.util.List;

public record CategoryResponse(
        long id,
        String name,
        boolean returnable,
        boolean active,
        List<String> attributes,
        int lowStockThreshold
) {
}
