package com.smartinventory.master.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.master.domain.BranchOffice;
import com.smartinventory.master.repo.BranchOfficeRepository;
import com.smartinventory.master.web.BranchOfficeRequest;
import com.smartinventory.master.web.BranchOfficeResponse;
import com.smartinventory.master.web.PageResponse;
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
public class BranchOfficeService {

    private static final String ENTITY = "BRANCH_OFFICE";

    private final BranchOfficeRepository offices;
    private final AuditWriter audit;

    public BranchOfficeService(BranchOfficeRepository offices, AuditWriter audit) {
        this.offices = offices;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<BranchOfficeResponse> list(Integer page, Integer size, String sort, Boolean active) {
        PageRequest request = PageRequests.parse(page, size, sort, active);
        Page<BranchOffice> result = offices.findByActive(PageRequests.activeOnly(active), request);
        return new PageResponse<>(
                result.getContent().stream().map(BranchOfficeService::response).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public BranchOfficeResponse get(long id) {
        return response(offices.findById(id).orElseThrow(MasterRules::missing));
    }

    public BranchOfficeResponse create(BranchOfficeRequest request, HttpServletRequest http) {
        String name = MasterRules.requiredName(request.name());
        String address = MasterRules.optional(request.address(), 500);
        String district = MasterRules.optional(request.district(), 120);
        String phone = MasterRules.optional(request.phone(), 32);
        if (offices.existsByNameAndActiveTrue(name)) {
            throw MasterRules.conflict();
        }
        LocalDateTime now = LocalDateTime.now();
        BranchOffice office = new BranchOffice();
        office.setName(name);
        office.setAddress(address);
        office.setDistrict(district);
        office.setPhone(phone);
        office.setActive(true);
        office.setCreatedAt(now);
        office.setUpdatedAt(now);
        save(office);
        List<String> fields = new ArrayList<>();
        fields.add("name");
        if (address != null) {
            fields.add("address");
        }
        if (district != null) {
            fields.add("district");
        }
        if (phone != null) {
            fields.add("phone");
        }
        audit.record("MASTER_CREATED", ENTITY, office.getId(), fields, http);
        return response(office);
    }

    public BranchOfficeResponse update(long id, BranchOfficeRequest request, HttpServletRequest http) {
        BranchOffice office = offices.findById(id).orElseThrow(MasterRules::missing);
        if (!office.isActive()) {
            throw MasterRules.conflict();
        }
        String name = MasterRules.requiredName(request.name());
        String address = MasterRules.optional(request.address(), 500);
        String district = MasterRules.optional(request.district(), 120);
        String phone = MasterRules.optional(request.phone(), 32);
        List<String> changed = new ArrayList<>();
        if (!office.getName().equals(name)) {
            if (offices.existsByNameAndActiveTrueAndIdNot(name, id)) {
                throw MasterRules.conflict();
            }
            office.setName(name);
            changed.add("name");
        }
        if (!Objects.equals(office.getAddress(), address)) {
            office.setAddress(address);
            changed.add("address");
        }
        if (!Objects.equals(office.getDistrict(), district)) {
            office.setDistrict(district);
            changed.add("district");
        }
        if (!Objects.equals(office.getPhone(), phone)) {
            office.setPhone(phone);
            changed.add("phone");
        }
        if (!changed.isEmpty()) {
            office.setUpdatedAt(LocalDateTime.now());
            save(office);
        }
        audit.record("MASTER_UPDATED", ENTITY, office.getId(), changed, http);
        return response(office);
    }

    public BranchOfficeResponse deactivate(long id, HttpServletRequest http) {
        BranchOffice office = offices.findById(id).orElseThrow(MasterRules::missing);
        if (!office.isActive()) {
            throw MasterRules.conflict();
        }
        office.setActive(false);
        office.setUpdatedAt(LocalDateTime.now());
        save(office);
        audit.record("MASTER_DEACTIVATED", ENTITY, office.getId(), List.of("active"), http);
        return response(office);
    }

    public BranchOfficeResponse activate(long id, HttpServletRequest http) {
        BranchOffice office = offices.findById(id).orElseThrow(MasterRules::missing);
        if (office.isActive()) {
            throw MasterRules.conflict();
        }
        if (offices.existsByNameAndActiveTrue(office.getName())) {
            throw MasterRules.conflict();
        }
        office.setActive(true);
        office.setUpdatedAt(LocalDateTime.now());
        save(office);
        audit.record("MASTER_ACTIVATED", ENTITY, office.getId(), List.of("active"), http);
        return response(office);
    }

    private void save(BranchOffice office) {
        try {
            offices.saveAndFlush(office);
        } catch (DataIntegrityViolationException ex) {
            throw MasterRules.conflict();
        }
    }

    private static BranchOfficeResponse response(BranchOffice office) {
        return new BranchOfficeResponse(
                office.getId(),
                office.getName(),
                office.getAddress(),
                office.getDistrict(),
                office.getPhone(),
                office.isActive()
        );
    }
}
