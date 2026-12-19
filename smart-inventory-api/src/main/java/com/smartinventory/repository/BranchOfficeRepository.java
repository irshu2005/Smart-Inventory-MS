package com.smartinventory.repository;

import com.smartinventory.entity.BranchOffice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BranchOfficeRepository extends JpaRepository<BranchOffice, Integer> {

    List<BranchOffice> findByStatusFlagOrderByIdDesc(int statusFlag);

    Optional<BranchOffice> findByIdAndStatusFlag(Integer id, int statusFlag);
}
