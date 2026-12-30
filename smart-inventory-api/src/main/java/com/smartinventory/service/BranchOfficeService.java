package com.smartinventory.service;

import com.smartinventory.dto.request.BranchOfficeRequest;
import com.smartinventory.dto.response.BranchOfficeResponse;
import com.smartinventory.entity.BranchOffice;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.BranchOfficeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class BranchOfficeService {

    private final BranchOfficeRepository branchOfficeRepository;

    public BranchOfficeService(BranchOfficeRepository branchOfficeRepository) {
        this.branchOfficeRepository = branchOfficeRepository;
    }

    public List<BranchOfficeResponse> findAll() {
        return branchOfficeRepository.findByStatusFlagOrderByIdDesc(1).stream().map(this::toResponse).toList();
    }

    public BranchOfficeResponse findById(Integer id) {
        return toResponse(getActive(id));
    }

    @Transactional
    public BranchOfficeResponse create(BranchOfficeRequest request) {
        BranchOffice office = new BranchOffice();
        apply(office, request);
        office.setStatusFlag(1);
        office.setLastModifiedDate(new Date());
        return toResponse(branchOfficeRepository.save(office));
    }

    @Transactional
    public BranchOfficeResponse update(Integer id, BranchOfficeRequest request) {
        BranchOffice office = getActive(id);
        apply(office, request);
        office.setLastModifiedDate(new Date());
        return toResponse(branchOfficeRepository.save(office));
    }

    @Transactional
    public void delete(Integer id) {
        BranchOffice office = getActive(id);
        office.setStatusFlag(0);
        office.setLastModifiedDate(new Date());
        branchOfficeRepository.save(office);
    }

    public BranchOffice getActive(Integer id) {
        return branchOfficeRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Branch office not found"));
    }

    private void apply(BranchOffice office, BranchOfficeRequest request) {
        office.setName(request.getName().trim());
        office.setAddress(trim(request.getAddress()));
        office.setDistrict(trim(request.getDistrict()));
        office.setPhoneNumber(trim(request.getPhoneNumber()));
    }

    private BranchOfficeResponse toResponse(BranchOffice office) {
        return BranchOfficeResponse.builder()
                .id(office.getId())
                .name(office.getName())
                .address(office.getAddress())
                .district(office.getDistrict())
                .phoneNumber(office.getPhoneNumber())
                .build();
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
