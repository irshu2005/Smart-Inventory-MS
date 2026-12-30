package com.smartinventory.repository;

import com.smartinventory.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Integer> {

    List<Category> findByStatusFlagOrderByIdDesc(int statusFlag);

    Optional<Category> findByIdAndStatusFlag(Integer id, int statusFlag);

    List<Category> findByStatusFlagAndCategoryTypeOrderByIdDesc(int statusFlag, int categoryType);
}
