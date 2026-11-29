package com.smartinventory.master.service;

import com.smartinventory.audit.service.AuditWriter;
import com.smartinventory.master.domain.Unit;
import com.smartinventory.master.repo.UnitRepository;
import com.smartinventory.master.web.PageResponse;
import com.smartinventory.master.web.UnitRequest;
import com.smartinventory.master.web.UnitResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class UnitService {

    private static final String ENTITY = "UNIT";

    private final UnitRepository units;
    private final AuditWriter audit;

    public UnitService(UnitRepository units, AuditWriter audit) {
        this.units = units;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public PageResponse<UnitResponse> list(Integer page, Integer size, String sort, Boolean active) {
        PageRequest request = PageRequests.parse(page, size, sort, active);
        Page<Unit> result = units.findByActive(PageRequests.activeOnly(active), request);
        return new PageResponse<>(
                result.getContent().stream().map(UnitService::response).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public UnitResponse get(long id) {
        return response(units.findById(id).orElseThrow(MasterRules::missing));
    }

    public UnitResponse create(UnitRequest request, HttpServletRequest http) {
        String name = MasterRules.requiredName(request.name());
        if (units.existsByNameAndActiveTrue(name)) {
            throw MasterRules.conflict();
        }
        LocalDateTime now = LocalDateTime.now();
        Unit unit = new Unit();
        unit.setName(name);
        unit.setActive(true);
        unit.setCreatedAt(now);
        unit.setUpdatedAt(now);
        save(unit);
        audit.record("MASTER_CREATED", ENTITY, unit.getId(), List.of("name"), http);
        return response(unit);
    }

    public UnitResponse update(long id, UnitRequest request, HttpServletRequest http) {
        Unit unit = units.findById(id).orElseThrow(MasterRules::missing);
        if (!unit.isActive()) {
            throw MasterRules.conflict();
        }
        String name = MasterRules.requiredName(request.name());
        List<String> changed = new ArrayList<>();
        if (!unit.getName().equals(name)) {
            if (units.existsByNameAndActiveTrueAndIdNot(name, id)) {
                throw MasterRules.conflict();
            }
            unit.setName(name);
            changed.add("name");
            unit.setUpdatedAt(LocalDateTime.now());
            save(unit);
        }
        audit.record("MASTER_UPDATED", ENTITY, unit.getId(), changed, http);
        return response(unit);
    }

    public UnitResponse deactivate(long id, HttpServletRequest http) {
        Unit unit = units.findById(id).orElseThrow(MasterRules::missing);
        if (!unit.isActive()) {
            throw MasterRules.conflict();
        }
        unit.setActive(false);
        unit.setUpdatedAt(LocalDateTime.now());
        save(unit);
        audit.record("MASTER_DEACTIVATED", ENTITY, unit.getId(), List.of("active"), http);
        return response(unit);
    }

    public UnitResponse activate(long id, HttpServletRequest http) {
        Unit unit = units.findById(id).orElseThrow(MasterRules::missing);
        if (unit.isActive()) {
            throw MasterRules.conflict();
        }
        if (units.existsByNameAndActiveTrue(unit.getName())) {
            throw MasterRules.conflict();
        }
        unit.setActive(true);
        unit.setUpdatedAt(LocalDateTime.now());
        save(unit);
        audit.record("MASTER_ACTIVATED", ENTITY, unit.getId(), List.of("active"), http);
        return response(unit);
    }

    private void save(Unit unit) {
        try {
            units.saveAndFlush(unit);
        } catch (DataIntegrityViolationException ex) {
            throw MasterRules.conflict();
        }
    }

    private static UnitResponse response(Unit unit) {
        return new UnitResponse(unit.getId(), unit.getName(), unit.isActive());
    }
}
