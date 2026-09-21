package com.shopco.catalog.repository;

import com.shopco.catalog.domain.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository
        extends JpaRepository<Category, UUID> {

    Optional<Category> findBySlugAndActiveTrue(
            String slug
    );

    boolean existsBySlug(String slug);

    boolean existsByNameIgnoreCase(String name);

    List<Category> findAllByActiveTrueOrderByNameAsc();
}