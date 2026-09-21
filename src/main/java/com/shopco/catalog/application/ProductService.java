package com.shopco.catalog.application;

import com.shopco.catalog.api.ProductCategoryResponse;
import com.shopco.catalog.api.ProductDetailResponse;
import com.shopco.catalog.api.ProductImageResponse;
import com.shopco.catalog.api.ProductSummaryResponse;
import com.shopco.catalog.api.ProductVariantResponse;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.repository.ProductRepository;
import com.shopco.catalog.repository.ProductSpecifications;
import com.shopco.shared.exception.InvalidProductFilterException;
import com.shopco.shared.exception.ProductNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

        private final ProductRepository productRepository;

        public ProductService(
                        ProductRepository productRepository) {
                this.productRepository = productRepository;
        }

        @Transactional(readOnly = true)
        public Page<ProductSummaryResponse> getProducts(
                        ProductSearchCriteria criteria,
                        Pageable pageable) {

                validateCriteria(criteria);

                return productRepository
                                .findAll(
                                                ProductSpecifications.matches(
                                                                criteria),
                                                pageable)
                                .map(this::toSummary);
        }

        @Transactional(readOnly = true)
        public ProductDetailResponse getProductBySlug(
                        String slug) {

                String normalizedSlug = slug.trim()
                                .toLowerCase(Locale.ROOT);

                Product product = productRepository
                                .findBySlugAndActiveTrue(
                                                normalizedSlug)
                                .orElseThrow(
                                                () -> new ProductNotFoundException(
                                                                normalizedSlug));

                return toDetail(product);
        }

        private void validateCriteria(
                        ProductSearchCriteria criteria) {

                if (criteria.minPrice() != null
                                && criteria.minPrice()
                                                .compareTo(BigDecimal.ZERO) < 0) {
                        throw new InvalidProductFilterException(
                                        "minPrice cannot be negative.");
                }

                if (criteria.maxPrice() != null
                                && criteria.maxPrice()
                                                .compareTo(BigDecimal.ZERO) < 0) {
                        throw new InvalidProductFilterException(
                                        "maxPrice cannot be negative.");
                }

                if (criteria.minPrice() != null
                                && criteria.maxPrice() != null
                                && criteria.minPrice()
                                                .compareTo(
                                                                criteria.maxPrice()) > 0) {
                        throw new InvalidProductFilterException(
                                        "minPrice cannot be greater than maxPrice.");
                }

                if (criteria.search() != null
                                && criteria.search().length() > 100) {
                        throw new InvalidProductFilterException(
                                        "Search text cannot exceed 100 characters.");
                }
        }

        private ProductSummaryResponse toSummary(
                        Product product) {

                String primaryImage = product.getImages()
                                .stream()
                                .filter(image -> image.isPrimaryImage())
                                .findFirst()
                                .map(image -> image.getImageUrl())
                                .orElse(null);

                return new ProductSummaryResponse(
                                product.getId(),
                                product.getName(),
                                product.getSlug(),
                                product.getBasePrice(),
                                product.getCurrency(),
                                primaryImage);
        }

        private ProductDetailResponse toDetail(
                        Product product) {

                List<ProductCategoryResponse> categories = product.getCategories()
                                .stream()
                                .sorted(
                                                Comparator.comparing(
                                                                category -> category.getName()
                                                                                .toLowerCase(
                                                                                                Locale.ROOT)))
                                .map(category -> new ProductCategoryResponse(
                                                category.getId(),
                                                category.getName(),
                                                category.getSlug()))
                                .toList();

                List<ProductVariantResponse> variants = product.getVariants()
                                .stream()
                                .filter(variant -> variant.isActive())
                                .sorted(
                                                Comparator.comparing(
                                                                variant -> variant.getSku()))
                                .map(variant -> {

                                        BigDecimal effectivePrice = variant.getPrice() != null
                                                        ? variant.getPrice()
                                                        : product.getBasePrice();

                                        return new ProductVariantResponse(
                                                        variant.getId(),
                                                        variant.getSku(),
                                                        variant.getColour(),
                                                        variant.getSize(),
                                                        variant.getPrice(),
                                                        effectivePrice);
                                })
                                .toList();

                List<ProductImageResponse> images = product.getImages()
                                .stream()
                                .sorted(
                                                Comparator.comparingInt(
                                                                image -> image.getSortOrder()))
                                .map(image -> new ProductImageResponse(
                                                image.getId(),
                                                image.getImageUrl(),
                                                image.getAltText(),
                                                image.getSortOrder(),
                                                image.isPrimaryImage()))
                                .toList();

                return new ProductDetailResponse(
                                product.getId(),
                                product.getName(),
                                product.getSlug(),
                                product.getDescription(),
                                product.getBasePrice(),
                                product.getCurrency(),
                                categories,
                                variants,
                                images);
        }
}