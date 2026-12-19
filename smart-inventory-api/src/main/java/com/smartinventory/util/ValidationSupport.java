package com.smartinventory.util;

import com.smartinventory.exception.ApiException;

import java.util.List;

public final class ValidationSupport {

    private ValidationSupport() {
    }

    public static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static void requireContiguousSpecs(List<String> specs) {
        boolean emptyFound = false;
        for (String spec : specs) {
            boolean empty = spec == null || spec.trim().isEmpty();
            if (!emptyFound && empty) {
                emptyFound = true;
            } else if (emptyFound && !empty) {
                throw ApiException.badRequest("Enter specifications in order without leaving gaps");
            }
        }
    }
}
