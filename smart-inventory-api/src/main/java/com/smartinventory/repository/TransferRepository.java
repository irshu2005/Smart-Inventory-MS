package com.smartinventory.repository;

import com.smartinventory.entity.Transfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Integer> {

    Optional<Transfer> findByIdAndStatusFlag(Integer id, int statusFlag);

    @Query("""
            select t from Transfer t
            left join fetch t.item i
            left join fetch i.category cat
            left join fetch i.unitsString
            left join fetch i.specification
            left join fetch t.branchOffice
            where t.statusFlag = 1
              and t.remainingQtyToReturn > 0
              and cat.categoryType = :returnableType
              and (:itemName is null or lower(i.name) like lower(concat('%', :itemName, '%')))
              and (:categoryId is null or cat.id = :categoryId)
              and (:branchOfficeId is null or t.branchOffice.id = :branchOfficeId)
              and (:requestNumber is null or t.transferRequestNumber = :requestNumber)
              and (:fromDate is null or t.transferDate >= :fromDate)
              and (:toDate is null or t.transferDate <= :toDate)
            order by t.id desc
            """)
    List<Transfer> findOpenReturnable(@Param("itemName") String itemName,
                                      @Param("categoryId") Integer categoryId,
                                      @Param("branchOfficeId") Integer branchOfficeId,
                                      @Param("requestNumber") String requestNumber,
                                      @Param("fromDate") Date fromDate,
                                      @Param("toDate") Date toDate,
                                      @Param("returnableType") int returnableType);

    long countByStatusFlagAndRemainingQtyToReturnGreaterThan(int statusFlag, int remainingQtyToReturn);
}
