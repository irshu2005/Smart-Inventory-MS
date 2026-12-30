package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long>, JpaSpecificationExecutor<StockMovement> {

    List<StockMovement> findByDocumentTypeAndDocumentIdOrderByIdAsc(String documentType, Long documentId);

    List<StockMovement> findByDocumentTypeAndDocumentIdInOrderByIdAsc(String documentType, Collection<Long> documentIds);

    boolean existsByStockLot_IdAndMovementType(long stockLotId, MovementType movementType);

    @Query("""
            select count(movement)
            from StockMovement movement
            where movement.stockLot.id = :stockLotId
              and (movement.repairDelta <> 0
                   or movement.writtenOffDelta <> 0
                   or movement.exemptDelta <> 0
                   or movement.movementType in :types)
            """)
    long countConditionActivity(@Param("stockLotId") long stockLotId, @Param("types") Collection<MovementType> types);
}