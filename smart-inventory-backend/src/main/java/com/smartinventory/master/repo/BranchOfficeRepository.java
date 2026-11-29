package com.smartinventory.master.repo;

import com.smartinventory.master.domain.BranchOffice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BranchOfficeRepository extends JpaRepository<BranchOffice, Long> {

    Page<BranchOffice> findByActive(boolean active, Pageable pageable);

    boolean existsByNameAndActiveTrue(String name);

    boolean existsByNameAndActiveTrueAndIdNot(String name, long id);
}
