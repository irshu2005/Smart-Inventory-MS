package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BranchOfficeResponse {

    private final Integer id;
    private final String name;
    private final String address;
    private final String district;
    private final String phoneNumber;
}
