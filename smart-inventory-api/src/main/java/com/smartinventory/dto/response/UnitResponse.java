package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.Date;

@Getter
@Builder
public class UnitResponse {

    private final Integer id;
    private final String value;
    private final Date lastModifiedDate;
}
