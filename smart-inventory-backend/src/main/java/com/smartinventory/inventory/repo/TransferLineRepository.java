package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.TransferLine;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TransferLineRepository extends JpaRepository<TransferLine, Long>, JpaSpecificationExecutor<TransferLine> {

    boolean existsByStockLot_Id(long stockLotId);

    boolean existsByStockLot_Category_Id(long categoryId);

    List<TransferLine> findByTransfer_IdOrderByIdAsc(long transferId);

    List<TransferLine> findByTransfer_IdInOrderByIdAsc(Collection<Long> transferIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select line from TransferLine line where line.id = :id")
    Optional<TransferLine> findByIdForUpdate(@Param("id") long id);
}