package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class DashboardResponse {

    private final long activeItems;
    private final long categories;
    private final long vendors;
    private final long branchOffices;
    private final long openTransfers;
    private final String username;
}
