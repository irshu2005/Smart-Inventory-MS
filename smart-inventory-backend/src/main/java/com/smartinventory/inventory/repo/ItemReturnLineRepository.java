package com.smartinventory.inventory.repo;

import com.smartinventory.inventory.domain.ItemReturnLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface ItemReturnLineRepository extends JpaRepository<ItemReturnLine, Long> {

    List<ItemReturnLine> findByItemReturn_IdOrderByIdAsc(long itemReturnId);

    List<ItemReturnLine> findByItemReturn_IdInOrderByIdAsc(Collection<Long> itemReturnIds);
}