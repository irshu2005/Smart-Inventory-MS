package com.smartinventory.inventory.service;

import com.smartinventory.common.exception.ApiException;
import org.springframework.http.HttpStatus;

final class StockRules {

    static final String INVALID = "The request is invalid";
    static final String CONFLICT = "The request conflicts with existing data";

    private StockRules() {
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
}
