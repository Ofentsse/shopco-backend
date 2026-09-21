package com.shopco.catalog.application;

import com.shopco.catalog.api.admin.CreateProductImageRequest;
import com.shopco.catalog.api.admin.CreateProductRequest;
import com.shopco.catalog.api.admin.CreateProductResponse;
import com.shopco.catalog.api.admin.CreateVariantRequest;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductImage;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.catalog.repository.CategoryRepository;
import com.shopco.catalog.repository.ProductRepository;
import com.shopco.catalog.repository.ProductVariantRepository;
import com.shopco.shared.exception.CategoryNotFoundException;
import com.shopco.shared.exception.ProductSkuAlreadyExistsException;
import com.shopco.shared.exception.ProductSlugAlreadyExistsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Service
public class AdminProductService {

        private final ProductRepository productRepository;
        private final CategoryRepository categoryRepository;
        private final ProductVariantRepository productVariantRepository;

        public AdminProductService(
                        ProductRepository productRepository,
                        CategoryRepository categoryRepository,
                        ProductVariantRepository productVariantRepository) {
                this.productRepository = productRepository;

                this.categoryRepository = categoryRepository;

                this.productVariantRepository = productVariantRepository;
        }

        @Transactional
        public CreateProductResponse createProduct(
                        CreateProductRequest request) {

                String normalizedSlug = request.slug()
                                .trim()
                                .toLowerCase(Locale.ROOT);

                if (productRepository.existsBySlug(
                                normalizedSlug)) {
                        throw new ProductSlugAlreadyExistsException(
                                        normalizedSlug);
                }

                validateVariantSkus(
                                request);

                Product product = new Product(
                                request.name().trim(),
                                normalizedSlug,
                                normalizeNullable(
                                                request.description()),
                                request.basePrice());

                addCategories(
                                product,
                                request);

                addVariants(
                                product,
                                request);

                addImages(
                                product,
                                request);

                Product saved = productRepository.save(product);

                return new CreateProductResponse(
                                saved.getId(),
                                saved.getName(),
                                saved.getSlug(),
                                saved.getBasePrice(),
                                saved.getCurrency(),
                                saved.getVariants().size(),
                                saved.getImages().size(),
                                saved.getCreatedAt());
        }

        private void addCategories(
                        Product product,
                        CreateProductRequest request) {

                if (request.categoryIds() == null) {
                        return;
                }

                for (var categoryId : request.categoryIds()) {

                        Category category = categoryRepository
                                        .findById(categoryId)
                                        .orElseThrow(
                                                        () -> new CategoryNotFoundException(
                                                                        categoryId));

                        product.addCategory(category);
                }
        }

        private void addVariants(
                        Product product,
                        CreateProductRequest request) {

                if (request.variants() == null) {
                        return;
                }

                for (CreateVariantRequest variant : request.variants()) {

                        ProductVariant entity = new ProductVariant(
                                        product,
                                        variant.sku()
                                                        .trim()
                                                        .toUpperCase(
                                                                        Locale.ROOT),
                                        normalizeNullable(
                                                        variant.colour()),
                                        normalizeNullable(
                                                        variant.size()),
                                        variant.price());

                        product.addVariant(entity);
                }
        }

        private void addImages(
                        Product product,
                        CreateProductRequest request) {

                if (request.images() == null) {
                        return;
                }

                for (CreateProductImageRequest image : request.images()) {

                        ProductImage entity = new ProductImage(
                                        product,
                                        image.imageUrl()
                                                        .trim(),
                                        normalizeNullable(
                                                        image.altText()),
                                        image.sortOrder(),
                                        image.primaryImage());

                        product.addImage(entity);
                }
        }

        private void validateVariantSkus(
                        CreateProductRequest request) {

                if (request.variants() == null) {
                        return;
                }

                Set<String> requestSkus = new HashSet<>();

                for (CreateVariantRequest variant : request.variants()) {

                        String sku = variant.sku()
                                        .trim()
                                        .toUpperCase(
                                                        Locale.ROOT);

                        if (!requestSkus.add(sku)) {
                                throw new ProductSkuAlreadyExistsException(
                                                sku);
                        }

                        if (productVariantRepository
                                        .existsBySku(sku)) {

                                throw new ProductSkuAlreadyExistsException(
                                                sku);
                        }
                }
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