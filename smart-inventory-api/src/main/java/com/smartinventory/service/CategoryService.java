package com.smartinventory.service;

import com.smartinventory.dto.request.CategoryRequest;
import com.smartinventory.dto.response.CategoryResponse;
import com.smartinventory.dto.response.Mappers;
import com.smartinventory.entity.Category;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.CategoryRepository;
import com.smartinventory.util.ValidationSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    public List<CategoryResponse> findAll() {
        return categoryRepository.findByStatusFlagOrderByIdDesc(1).stream()
                .map(Mappers::toCategory)
                .toList();
    }

    public List<CategoryResponse> findReturnable() {
        return categoryRepository.findByStatusFlagAndCategoryTypeOrderByIdDesc(1, Category.TYPE_RETURNABLE).stream()
                .map(Mappers::toCategory)
                .toList();
    }

    public CategoryResponse findById(Integer id) {
        return Mappers.toCategory(getActive(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        validateSpecs(request);
        Category category = new Category();
        apply(category, request);
        category.setStatusFlag(1);
        category.setLastModifiedDate(new Date());
        return Mappers.toCategory(categoryRepository.save(category));
    }

    @Transactional
    public CategoryResponse update(Integer id, CategoryRequest request) {
        validateSpecs(request);
        Category category = getActive(id);
        apply(category, request);
        category.setLastModifiedDate(new Date());
        return Mappers.toCategory(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Integer id) {
        Category category = getActive(id);
        category.setStatusFlag(0);
        category.setLastModifiedDate(new Date());
        categoryRepository.save(category);
    }

    public Category getActive(Integer id) {
        return categoryRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Category not found"));
    }

    private void apply(Category category, CategoryRequest request) {
        category.setCategoryName(request.getCategoryName().trim());
        category.setCategoryType(request.getCategoryType());
        category.setSpecification1(trim(request.getSpecification1()));
        category.setSpecification2(trim(request.getSpecification2()));
        category.setSpecification3(trim(request.getSpecification3()));
        category.setSpecification4(trim(request.getSpecification4()));
        category.setSpecification5(trim(request.getSpecification5()));
        category.setSpecification6(trim(request.getSpecification6()));
        category.setSpecification7(trim(request.getSpecification7()));
        category.setSpecification8(trim(request.getSpecification8()));
        category.setSpecification9(trim(request.getSpecification9()));
        category.setSpecification10(trim(request.getSpecification10()));
    }

    private void validateSpecs(CategoryRequest request) {
        ValidationSupport.requireContiguousSpecs(Arrays.asList(
                request.getSpecification1(), request.getSpecification2(), request.getSpecification3(),
                request.getSpecification4(), request.getSpecification5(), request.getSpecification6(),
                request.getSpecification7(), request.getSpecification8(), request.getSpecification9(),
                request.getSpecification10()));
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }
}
