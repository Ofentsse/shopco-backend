package com.shopco.catalog.application;

import com.shopco.catalog.api.CategoryResponse;
import com.shopco.catalog.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

        private final CategoryRepository categoryRepository;

        public CategoryService(
                        CategoryRepository categoryRepository) {
                this.categoryRepository = categoryRepository;
        }

        @Transactional(readOnly = true)
        public List<CategoryResponse> getCategories() {

                return categoryRepository
                                .findAllByActiveTrueOrderByNameAsc()
                                .stream()
                                .map(category -> new CategoryResponse(
                                                category.getId(),
                                                category.getName(),
                                                category.getSlug(),
                                                category.getDescription(),
                                                category.getCreatedAt()))
                                .toList();
        }
}