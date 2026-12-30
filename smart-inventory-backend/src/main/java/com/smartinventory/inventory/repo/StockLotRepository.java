package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.StockLot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockLotRepository extends JpaRepository<StockLot, Long>, JpaSpecificationExecutor<StockLot> {

    long countByCategory_Id(long categoryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select lot from StockLot lot where lot.id = :id")
    Optional<StockLot> findByIdForUpdate(@Param("id") long id);
}