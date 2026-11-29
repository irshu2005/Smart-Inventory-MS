package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.StockLot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockLotRepository extends JpaRepository<StockLot, Long> {

    long countByCategory_Id(long categoryId);
}
