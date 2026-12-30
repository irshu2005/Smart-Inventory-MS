package com.smartinventory.audit.service;

import com.smartinventory.audit.domain.AuditEvent;
import com.smartinventory.audit.repo.AuditEventRepository;
import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class AuditWriter {

    private static final Set<String> FIELD_NAMES = Set.of(
            "name", "address", "phone", "district", "returnable", "attributes", "active",
            "category", "vendor", "unit", "purchaseOrderNo", "purchaseDate", "rate", "quantity",
            "rackNo", "partsNumber", "serialNumber",
            "requestNumber", "branchOffice", "transferDate", "lines",
            "returnNumber", "returnDate",
            "username", "role", "password", "unlocked", "mustChangePassword", "lowStockThreshold");

    private final AuditEventRepository events;
    private final AppUserRepository users;
    private final ClientIpResolver clientIps;

    public AuditWriter(AuditEventRepository events, AppUserRepository users, ClientIpResolver clientIps) {
        this.events = events;
        this.users = users;
        this.clientIps = clientIps;
    }

    public void record(String action, String entityType, long entityId, List<String> changedFields, HttpServletRequest request) {
        if (changedFields.isEmpty()) {
            return;
        }
        AuditEvent event = new AuditEvent();
        event.setActor(actor());
        event.setAction(action);
        event.setEntityType(entityType);
        event.setEntityId(entityId);
        event.setCreatedAt(LocalDateTime.now());
        event.setIpAddress(clientIps.resolve(request));
        event.setDetail(fieldNames(changedFields));
        events.save(event);
    }

    private AppUser actor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return users.getReferenceById(Long.parseLong(jwt.getSubject()));
        }
        throw new IllegalStateException("audit actor is unavailable");
    }

    private static String fieldNames(List<String> changedFields) {
        StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < changedFields.size(); index++) {
            String field = changedFields.get(index);
            if (!FIELD_NAMES.contains(field)) {
                throw new IllegalArgumentException("unsupported audit field");
            }
            if (index > 0) {
                json.append(',');
            }
            json.append('"').append(field).append('"');
        }
        json.append(']');
        return json.toString();
    }
}