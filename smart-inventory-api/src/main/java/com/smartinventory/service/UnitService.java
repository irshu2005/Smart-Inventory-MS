package com.smartinventory.service;

import com.smartinventory.dto.request.UnitRequest;
import com.smartinventory.dto.response.UnitResponse;
import com.smartinventory.entity.UnitsString;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.UnitsStringRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class UnitService {

    private final UnitsStringRepository unitsStringRepository;

    public UnitService(UnitsStringRepository unitsStringRepository) {
        this.unitsStringRepository = unitsStringRepository;
    }

    public List<UnitResponse> findAll() {
        return unitsStringRepository.findByStatusFlagOrderByIdDesc(1).stream().map(this::toResponse).toList();
    }

    public UnitResponse findById(Integer id) {
        return toResponse(getActive(id));
    }

    @Transactional
    public UnitResponse create(UnitRequest request) {
        UnitsString unit = new UnitsString();
        unit.setValue(request.getValue().trim());
        unit.setStatusFlag(1);
        unit.setDateTime(new Date());
        unit.setLastModifiedDate(new Date());
        return toResponse(unitsStringRepository.save(unit));
    }

    @Transactional
    public UnitResponse update(Integer id, UnitRequest request) {
        UnitsString unit = getActive(id);
        unit.setValue(request.getValue().trim());
        unit.setLastModifiedDate(new Date());
        return toResponse(unitsStringRepository.save(unit));
    }

    @Transactional
    public void delete(Integer id) {
        UnitsString unit = getActive(id);
        unit.setStatusFlag(0);
        unit.setLastModifiedDate(new Date());
        unitsStringRepository.save(unit);
    }

    public UnitsString getActive(Integer id) {
        return unitsStringRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Unit not found"));
    }

    private UnitResponse toResponse(UnitsString unit) {
        return UnitResponse.builder()
                .id(unit.getId())
                .value(unit.getValue())
                .lastModifiedDate(unit.getLastModifiedDate())
                .build();
    }
}
