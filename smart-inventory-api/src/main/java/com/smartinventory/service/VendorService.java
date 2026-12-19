package com.smartinventory.service;

import com.smartinventory.dto.request.VendorRequest;
import com.smartinventory.dto.response.VendorResponse;
import com.smartinventory.entity.Vendor;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.VendorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class VendorService {

    private final VendorRepository vendorRepository;

    public VendorService(VendorRepository vendorRepository) {
        this.vendorRepository = vendorRepository;
    }

    public List<VendorResponse> findAll() {
        return vendorRepository.findByStatusFlagOrderByIdDesc(1).stream().map(this::toResponse).toList();
    }

    public VendorResponse findById(Integer id) {
        return toResponse(getActive(id));
    }

    @Transactional
    public VendorResponse create(VendorRequest request) {
        Vendor vendor = new Vendor();
        apply(vendor, request);
        vendor.setStatusFlag(1);
        vendor.setLastModifiedDate(new Date());
        return toResponse(vendorRepository.save(vendor));
    }

    @Transactional
    public VendorResponse update(Integer id, VendorRequest request) {
        Vendor vendor = getActive(id);
        apply(vendor, request);
        vendor.setLastModifiedDate(new Date());
        return toResponse(vendorRepository.save(vendor));
    }

    @Transactional
    public void delete(Integer id) {
        Vendor vendor = getActive(id);
        vendor.setStatusFlag(0);
        vendor.setLastModifiedDate(new Date());
        vendorRepository.save(vendor);
    }

    public Vendor getActive(Integer id) {
        return vendorRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Vendor not found"));
    }

    private void apply(Vendor vendor, VendorRequest request) {
        vendor.setName(request.getName().trim());
        vendor.setAddress(request.getAddress().trim());
        vendor.setPhoneNumber(request.getPhoneNumber() == null ? null : request.getPhoneNumber().trim());
    }

    private VendorResponse toResponse(Vendor vendor) {
        return VendorResponse.builder()
                .id(vendor.getId())
                .name(vendor.getName())
                .address(vendor.getAddress())
                .phoneNumber(vendor.getPhoneNumber())
                .build();
    }
}
