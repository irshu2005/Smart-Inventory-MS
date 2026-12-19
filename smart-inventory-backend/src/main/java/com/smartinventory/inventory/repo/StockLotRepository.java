package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.StockLot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface StockLotRepository extends JpaRepository<StockLot, Long>, JpaSpecificationExecutor<StockLot> {

    long countByCategory_Id(long categoryId);
}
