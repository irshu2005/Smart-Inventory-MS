package com.smartinventory.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.Date;

@Getter
@Builder
public class ProfileResponse {

    private final String username;
    private final String role;
    private final boolean active;
    private final Date lastLoginDate;
    private final Date lastModifiedDate;
}
