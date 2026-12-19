package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.StockLotAttribute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface StockLotAttributeRepository extends JpaRepository<StockLotAttribute, Long> {

    List<StockLotAttribute> findByStockLot_IdOrderByPositionAsc(long stockLotId);

    List<StockLotAttribute> findByStockLot_IdInOrderByPositionAsc(Collection<Long> stockLotIds);
}
