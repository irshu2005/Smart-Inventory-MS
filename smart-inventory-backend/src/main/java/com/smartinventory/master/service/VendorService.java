package com.smartinventory.master.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.master.domain.Vendor;
import com.smartinventory.master.repo.VendorRepository;
import com.smartinventory.master.web.PageResponse;
import com.smartinventory.master.web.VendorRequest;
import com.smartinventory.master.web.VendorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class VendorService {

    private static final String ENTITY = "VENDOR";

    private final VendorRepository vendors;
    private final AuditWriter audit;

    public VendorService(VendorRepository vendors, AuditWriter audit) {
        this.vendors = vendors;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<VendorResponse> list(Integer page, Integer size, String sort, Boolean active) {
        PageRequest request = PageRequests.parse(page, size, sort, active);
        Page<Vendor> result = vendors.findByActive(PageRequests.activeOnly(active), request);
        return new PageResponse<>(
                result.getContent().stream().map(VendorService::response).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public VendorResponse get(long id) {
        return response(vendors.findById(id).orElseThrow(MasterRules::missing));
    }

    public VendorResponse create(VendorRequest request, HttpServletRequest http) {
        String name = MasterRules.requiredName(request.name());
        String address = MasterRules.optional(request.address(), 500);
        String phone = MasterRules.optional(request.phone(), 32);
        if (vendors.existsByNameAndActiveTrue(name)) {
            throw MasterRules.conflict();
        }
        LocalDateTime now = LocalDateTime.now();
        Vendor vendor = new Vendor();
        vendor.setName(name);
        vendor.setAddress(address);
        vendor.setPhone(phone);
        vendor.setActive(true);
        vendor.setCreatedAt(now);
        vendor.setUpdatedAt(now);
        save(vendor);
        audit.record("MASTER_CREATED", ENTITY, vendor.getId(), present("name", name, "address", address, "phone", phone), http);
        return response(vendor);
    }

    public VendorResponse update(long id, VendorRequest request, HttpServletRequest http) {
        Vendor vendor = vendors.findById(id).orElseThrow(MasterRules::missing);
        if (!vendor.isActive()) {
            throw MasterRules.conflict();
        }
        String name = MasterRules.requiredName(request.name());
        String address = MasterRules.optional(request.address(), 500);
        String phone = MasterRules.optional(request.phone(), 32);
        List<String> changed = new ArrayList<>();
        if (!vendor.getName().equals(name)) {
            if (vendors.existsByNameAndActiveTrueAndIdNot(name, id)) {
                throw MasterRules.conflict();
            }
            vendor.setName(name);
            changed.add("name");
        }
        if (!Objects.equals(vendor.getAddress(), address)) {
            vendor.setAddress(address);
            changed.add("address");
        }
        if (!Objects.equals(vendor.getPhone(), phone)) {
            vendor.setPhone(phone);
            changed.add("phone");
        }
        if (!changed.isEmpty()) {
            vendor.setUpdatedAt(LocalDateTime.now());
            save(vendor);
        }
        audit.record("MASTER_UPDATED", ENTITY, vendor.getId(), changed, http);
        return response(vendor);
    }

    public VendorResponse deactivate(long id, HttpServletRequest http) {
        Vendor vendor = vendors.findById(id).orElseThrow(MasterRules::missing);
        if (!vendor.isActive()) {
            throw MasterRules.conflict();
        }
        vendor.setActive(false);
        vendor.setUpdatedAt(LocalDateTime.now());
        save(vendor);
        audit.record("MASTER_DEACTIVATED", ENTITY, vendor.getId(), List.of("active"), http);
        return response(vendor);
    }

    public VendorResponse activate(long id, HttpServletRequest http) {
        Vendor vendor = vendors.findById(id).orElseThrow(MasterRules::missing);
        if (vendor.isActive()) {
            throw MasterRules.conflict();
        }
        if (vendors.existsByNameAndActiveTrue(vendor.getName())) {
            throw MasterRules.conflict();
        }
        vendor.setActive(true);
        vendor.setUpdatedAt(LocalDateTime.now());
        save(vendor);
        audit.record("MASTER_ACTIVATED", ENTITY, vendor.getId(), List.of("active"), http);
        return response(vendor);
    }

    private static List<String> present(String nameField, String name, String addressField, String address, String phoneField, String phone) {
        List<String> fields = new ArrayList<>();
        fields.add(nameField);
        if (address != null) {
            fields.add(addressField);
        }
        if (phone != null) {
            fields.add(phoneField);
        }
        return fields;
    }

    private void save(Vendor vendor) {
        try {
            vendors.saveAndFlush(vendor);
        } catch (DataIntegrityViolationException ex) {
            throw MasterRules.conflict();
        }
    }

    private static VendorResponse response(Vendor vendor) {
        return new VendorResponse(vendor.getId(), vendor.getName(), vendor.getAddress(), vendor.getPhone(), vendor.isActive());
    }
}
