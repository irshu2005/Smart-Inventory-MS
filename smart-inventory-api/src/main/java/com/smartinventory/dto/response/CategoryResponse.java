package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.Date;

@Getter
@Builder
public class CategoryResponse {

    private final Integer id;
    private final String categoryName;
    private final int categoryType;
    private final String categoryTypeLabel;
    private final String specification1;
    private final String specification2;
    private final String specification3;
    private final String specification4;
    private final String specification5;
    private final String specification6;
    private final String specification7;
    private final String specification8;
    private final String specification9;
    private final String specification10;
    private final Date lastModifiedDate;
}
