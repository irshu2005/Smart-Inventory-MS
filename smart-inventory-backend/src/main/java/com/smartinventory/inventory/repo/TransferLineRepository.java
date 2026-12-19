package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.TransferLine;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransferLineRepository extends JpaRepository<TransferLine, Long> {

    boolean existsByStockLot_Id(long stockLotId);
}
