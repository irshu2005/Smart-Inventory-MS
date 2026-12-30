package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.ItemReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ItemReturnRepository extends JpaRepository<ItemReturn, Long>, JpaSpecificationExecutor<ItemReturn> {

    boolean existsByReturnNumberIgnoreCase(String returnNumber);
}