package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TransferRepository extends JpaRepository<Transfer, Long>, JpaSpecificationExecutor<Transfer> {

    boolean existsByRequestNumberIgnoreCase(String requestNumber);
}