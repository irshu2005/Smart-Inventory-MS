package com.smartinventory.support;

import org.springframework.context.annotation.Profile;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Test fixture for server-side role checks. Method security is not enabled yet,
 * so this endpoint currently answers every authenticated caller.
 */
@Profile("test")
@RestController
public class AdminProbeController {

    @GetMapping("/api/test/admin-only")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> adminOnly() {
        return Map.of("scope", "admin-only");
    }
}
