package com.smartinventory.config;

import java.util.Arrays;
import java.util.List;

public final class CorsOrigins {

    private CorsOrigins() {
    }

    public static List<String> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        List<String> origins = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
        for (String origin : origins) {
            if (origin.indexOf('*') >= 0) {
                throw new IllegalStateException("CORS origins must be explicit. Wildcard origins are not allowed.");
            }
        }
        return List.copyOf(origins);
    }
}
