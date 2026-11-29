package com.smartinventory.master.repo;

import com.smartinventory.master.domain.CategoryAttribute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CategoryAttributeRepository extends JpaRepository<CategoryAttribute, Long> {

    List<CategoryAttribute> findByCategory_IdOrderByPositionAsc(long categoryId);

    List<CategoryAttribute> findByCategory_IdInOrderByPositionAsc(Collection<Long> categoryIds);
}
