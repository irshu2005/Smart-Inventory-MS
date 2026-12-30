package com.smartinventory.repository;

import com.smartinventory.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<Item, Integer> {

    Optional<Item> findByIdAndStatusFlag(Integer id, int statusFlag);

    @Query("""
            select i from Item i
            left join fetch i.category
            left join fetch i.vendor
            left join fetch i.unitsString
            left join fetch i.specification
            where i.statusFlag = 1
              and i.addedType = :addedType
              and i.accountTransferStatus <> :hiddenStatus
            order by i.id desc
            """)
    List<Item> findAddedItems(@Param("addedType") int addedType,
                              @Param("hiddenStatus") int hiddenStatus);

    @Query("""
            select i from Item i
            left join fetch i.category
            left join fetch i.vendor
            left join fetch i.unitsString
            left join fetch i.specification
            where i.statusFlag = 1
              and i.quantity > 0
              and i.accountTransferStatus <> :hiddenStatus
              and (:name is null or lower(i.name) like lower(concat('%', :name, '%')))
              and (:categoryId is null or i.category.id = :categoryId)
              and (:vendorId is null or i.vendor.id = :vendorId)
              and (:rackNo is null or i.rackNo like concat('%', :rackNo, '%'))
              and (:fromDate is null or i.purchaseDate >= :fromDate)
              and (:toDate is null or i.purchaseDate <= :toDate)
              and (:spec1 is null or i.specification.specification1 = :spec1)
              and (:spec2 is null or i.specification.specification2 = :spec2)
              and (:spec3 is null or i.specification.specification3 = :spec3)
              and (:spec4 is null or i.specification.specification4 = :spec4)
              and (:spec5 is null or i.specification.specification5 = :spec5)
              and (:spec6 is null or i.specification.specification6 = :spec6)
              and (:spec7 is null or i.specification.specification7 = :spec7)
              and (:spec8 is null or i.specification.specification8 = :spec8)
              and (:spec9 is null or i.specification.specification9 = :spec9)
              and (:spec10 is null or i.specification.specification10 = :spec10)
            order by i.id desc
            """)
    List<Item> searchStock(@Param("name") String name,
                           @Param("categoryId") Integer categoryId,
                           @Param("vendorId") Integer vendorId,
                           @Param("rackNo") String rackNo,
                           @Param("fromDate") Date fromDate,
                           @Param("toDate") Date toDate,
                           @Param("spec1") String spec1,
                           @Param("spec2") String spec2,
                           @Param("spec3") String spec3,
                           @Param("spec4") String spec4,
                           @Param("spec5") String spec5,
                           @Param("spec6") String spec6,
                           @Param("spec7") String spec7,
                           @Param("spec8") String spec8,
                           @Param("spec9") String spec9,
                           @Param("spec10") String spec10,
                           @Param("hiddenStatus") int hiddenStatus);

    long countByStatusFlag(int statusFlag);
}
