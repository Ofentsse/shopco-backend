package com.shopco.catalog.application;

import com.shopco.catalog.api.CategoryResponse;
import com.shopco.catalog.api.admin.CreateCategoryRequest;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.repository.CategoryRepository;
import com.shopco.shared.exception.CategoryAlreadyExistsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AdminCategoryService {

        private final CategoryRepository categoryRepository;

        public AdminCategoryService(
                        CategoryRepository categoryRepository) {
                this.categoryRepository = categoryRepository;
        }

        @Transactional
        public CategoryResponse createCategory(
                        CreateCategoryRequest request) {

                String name = request.name().trim();

                String slug = request.slug()
                                .trim()
                                .toLowerCase(Locale.ROOT);

                if (categoryRepository
                                .existsByNameIgnoreCase(name)) {

                        throw new CategoryAlreadyExistsException(
                                        "A category named '" +
                                                        name +
                                                        "' already exists.");
                }

                if (categoryRepository
                                .existsBySlug(slug)) {

                        throw new CategoryAlreadyExistsException(
                                        "A category with slug '" +
                                                        slug +
                                                        "' already exists.");
                }

                Category category = new Category(
                                name,
                                slug,
                                normalizeNullable(
                                                request.description()));

                Category saved = categoryRepository.save(category);

                return new CategoryResponse(
                                saved.getId(),
                                saved.getName(),
                                saved.getSlug(),
                                saved.getDescription(),
                                saved.getCreatedAt());
        }

        private String normalizeNullable(
                        String value) {

                if (value == null) {
                        return null;
                }

                String trimmed = value.trim();

                return trimmed.isEmpty()
                                ? null
                                : trimmed;
        }
}