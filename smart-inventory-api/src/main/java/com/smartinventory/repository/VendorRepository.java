package com.smartinventory.repository;

import com.smartinventory.entity.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VendorRepository extends JpaRepository<Vendor, Integer> {

    List<Vendor> findByStatusFlagOrderByIdDesc(int statusFlag);

    Optional<Vendor> findByIdAndStatusFlag(Integer id, int statusFlag);
}
