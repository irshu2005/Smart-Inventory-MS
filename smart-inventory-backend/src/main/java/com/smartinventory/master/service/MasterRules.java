package com.smartinventory.master.service;

import com.smartinventory.common.exception.ApiException;
import org.springframework.http.HttpStatus;

final class MasterRules {

    static final String INVALID = "The request is invalid";
    static final String CONFLICT = "The request conflicts with existing data";

    private MasterRules() {
    }

    static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, INVALID);
    }

    static ApiException conflict() {
        return new ApiException(HttpStatus.CONFLICT, CONFLICT);
    }

    static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, INVALID);
    }

    static String requiredName(String raw) {
        String name = trim(raw);
        if (name.isEmpty() || name.length() > 150) {
            throw invalid();
        }
        return name;
    }

    static String optional(String raw, int maxLength) {
        if (raw == null) {
            return null;
        }
        String value = trim(raw);
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > maxLength) {
            throw invalid();
        }
        return value;
    }

    static String trim(String raw) {
        return raw == null ? "" : raw.trim();
    }
}
