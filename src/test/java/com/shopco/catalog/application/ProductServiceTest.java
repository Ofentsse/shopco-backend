package com.shopco.catalog.application;

import com.shopco.catalog.api.ProductDetailResponse;
import com.shopco.catalog.api.ProductSummaryResponse;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.domain.Product;
import com.shopco.catalog.domain.ProductImage;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.catalog.repository.ProductRepository;
import com.shopco.shared.exception.InvalidProductFilterException;
import com.shopco.shared.exception.ProductNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for public catalog browsing and product detail mapping.
 * No Spring context, database, Docker, or external network is required.
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    private static final Pageable PAGEABLE = PageRequest.of(0, 10);

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService service;

    private static ProductSearchCriteria criteria(
            String search, BigDecimal minimum, BigDecimal maximum) {
        return new ProductSearchCriteria(search, null, minimum, maximum, null, null);
    }

    private static ProductSearchCriteria noFilters() {
        return criteria(null, null, null);
    }

    private static Product product() {
        return new Product(
                "Safety Boots", "safety-boots", "Steel-toe work boots",
                new BigDecimal("450.00"));
    }

    private void givenPage(Product... products) {
        when(productRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<Product>>any(),
                eq(PAGEABLE)))
                .thenReturn(new PageImpl<>(List.of(products), PAGEABLE, products.length));
    }

    private void givenProductBySlug(String slug, Product product) {
        when(productRepository.findBySlugAndActiveTrue(slug))
                .thenReturn(Optional.of(product));
    }

    @Test
    void getProducts_rejectsNegativeMinimumPrice() {
        InvalidProductFilterException exception = assertThrows(
                InvalidProductFilterException.class,
                () -> service.getProducts(criteria(null, new BigDecimal("-0.01"), null), PAGEABLE));

        assertEquals("minPrice cannot be negative.", exception.getMessage());
        verifyNoInteractions(productRepository);
    }

    @Test
    void getProducts_rejectsNegativeMaximumPrice() {
        InvalidProductFilterException exception = assertThrows(
                InvalidProductFilterException.class,
                () -> service.getProducts(criteria(null, null, new BigDecimal("-1.00")), PAGEABLE));

        assertEquals("maxPrice cannot be negative.", exception.getMessage());
        verifyNoInteractions(productRepository);
    }

    @Test
    void getProducts_rejectsMinimumGreaterThanMaximum() {
        InvalidProductFilterException exception = assertThrows(
                InvalidProductFilterException.class,
                () -> service.getProducts(
                        criteria(null, new BigDecimal("500.00"), new BigDecimal("499.99")),
                        PAGEABLE));

        assertEquals("minPrice cannot be greater than maxPrice.", exception.getMessage());
        verifyNoInteractions(productRepository);
    }

    @Test
    void getProducts_rejectsSearchLongerThanOneHundredCharacters() {
        InvalidProductFilterException exception = assertThrows(
                InvalidProductFilterException.class,
                () -> service.getProducts(criteria("x".repeat(101), null, null), PAGEABLE));

        assertEquals("Search text cannot exceed 100 characters.", exception.getMessage());
        verifyNoInteractions(productRepository);
    }

    @Test
    void getProducts_acceptsZeroPriceBounds() {
        givenPage();

        Page<ProductSummaryResponse> result = service.getProducts(
                criteria(null, BigDecimal.ZERO, BigDecimal.ZERO), PAGEABLE);

        assertTrue(result.isEmpty());
        verify(productRepository).findAll(
                org.mockito.ArgumentMatchers.<Specification<Product>>any(), eq(PAGEABLE));
    }

    @Test
    void getProducts_acceptsEqualNonzeroPriceBounds() {
        givenPage();

        assertTrue(service.getProducts(
                criteria(null, new BigDecimal("250"), new BigDecimal("250")),
                PAGEABLE).isEmpty());
    }

    @Test
    void getProducts_acceptsSearchOfExactlyOneHundredCharacters() {
        givenPage();

        assertTrue(service.getProducts(criteria("x".repeat(100), null, null),
                PAGEABLE).isEmpty());
    }

    @Test
    void getProducts_acceptsUnfilteredEmptyPage() {
        givenPage();

        Page<ProductSummaryResponse> result = service.getProducts(noFilters(), PAGEABLE);

        assertEquals(0, result.getTotalElements());
        assertTrue(result.getContent().isEmpty());
    }

    @Test
    void getProducts_mapsProductSummaryAndPrimaryImage() {
        Product product = product();
        product.addImage(new ProductImage(product, "https://example.test/secondary.png",
                "Side view", 1, false));
        product.addImage(new ProductImage(product, "https://example.test/primary.png",
                "Front view", 0, true));
        givenPage(product);

        ProductSummaryResponse summary = service.getProducts(noFilters(), PAGEABLE)
                .getContent().getFirst();

        assertEquals("Safety Boots", summary.name());
        assertEquals("safety-boots", summary.slug());
        assertEquals(new BigDecimal("450.00"), summary.price());
        assertEquals("ZAR", summary.currency());
        assertEquals("https://example.test/primary.png", summary.primaryImageUrl());
    }

    @Test
    void getProducts_returnsNullImageWhenProductHasNoImages() {
        givenPage(product());

        ProductSummaryResponse summary = service.getProducts(noFilters(), PAGEABLE)
                .getContent().getFirst();

        assertNull(summary.primaryImageUrl());
    }

    @Test
    void getProducts_returnsNullImageWhenNoImageIsPrimary() {
        Product product = product();
        product.addImage(new ProductImage(product, "https://example.test/side.png",
                "Side view", 0, false));
        givenPage(product);

        ProductSummaryResponse summary = service.getProducts(noFilters(), PAGEABLE)
                .getContent().getFirst();

        assertNull(summary.primaryImageUrl());
    }

    @Test
    void getProducts_mapsEveryProductInPage() {
        Product first = product();
        Product second = new Product("Work Gloves", "work-gloves", "Gloves",
                new BigDecimal("99.00"));
        givenPage(first, second);

        Page<ProductSummaryResponse> response = service.getProducts(noFilters(), PAGEABLE);

        assertEquals(2, response.getTotalElements());
        assertEquals(List.of("safety-boots", "work-gloves"),
                response.getContent().stream().map(ProductSummaryResponse::slug).toList());
    }

    @Test
    void getProductBySlug_normalizesCaseAndWhitespace() {
        givenProductBySlug("safety-boots", product());

        ProductDetailResponse detail = service.getProductBySlug("  SAFETY-BOOTS  ");

        assertEquals("safety-boots", detail.slug());
        verify(productRepository).findBySlugAndActiveTrue("safety-boots");
    }

    @Test
    void getProductBySlug_throwsWhenActiveProductDoesNotExist() {
        when(productRepository.findBySlugAndActiveTrue("missing"))
                .thenReturn(Optional.empty());

        ProductNotFoundException exception = assertThrows(
                ProductNotFoundException.class,
                () -> service.getProductBySlug(" Missing "));

        assertTrue(exception.getMessage().contains("missing"));
    }

    @Test
    void getProductBySlug_returnsEmptyCollectionsWhenNoneExist() {
        givenProductBySlug("safety-boots", product());

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertTrue(detail.categories().isEmpty());
        assertTrue(detail.variants().isEmpty());
        assertTrue(detail.images().isEmpty());
        assertEquals("Steel-toe work boots", detail.description());
        assertEquals(new BigDecimal("450.00"), detail.basePrice());
        assertEquals("ZAR", detail.currency());
    }

    @Test
    void getProductBySlug_sortsCategoriesCaseInsensitively() {
        Product product = product();
        product.addCategory(new Category("Workwear", "workwear", null));
        product.addCategory(new Category("accessories", "accessories", null));
        product.addCategory(new Category("Boots", "boots", null));
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertEquals(List.of("accessories", "Boots", "Workwear"),
                detail.categories().stream().map(c -> c.name()).toList());
    }

    @Test
    void getProductBySlug_excludesInactiveVariants() {
        Product product = product();
        product.addVariant(new ProductVariant(product, "ACTIVE-1", "Black", "9", null));
        ProductVariant inactiveVariant = mock(ProductVariant.class);
        when(inactiveVariant.isActive()).thenReturn(false);
        product.addVariant(inactiveVariant);
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertEquals(1, detail.variants().size());
        assertEquals("ACTIVE-1", detail.variants().getFirst().sku());
    }

    @Test
    void getProductBySlug_sortsActiveVariantsBySku() {
        Product product = product();
        product.addVariant(new ProductVariant(product, "SKU-Z", "Black", "9", null));
        product.addVariant(new ProductVariant(product, "SKU-A", "Brown", "8", null));
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertEquals(List.of("SKU-A", "SKU-Z"),
                detail.variants().stream().map(v -> v.sku()).toList());
    }

    @Test
    void getProductBySlug_usesBasePriceWhenVariantPriceIsNull() {
        Product product = product();
        product.addVariant(new ProductVariant(product, "SKU-A", "Black", "9", null));
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertNull(detail.variants().getFirst().price());
        assertEquals(new BigDecimal("450.00"),
                detail.variants().getFirst().effectivePrice());
    }

    @Test
    void getProductBySlug_usesExplicitVariantPriceWhenPresent() {
        Product product = product();
        product.addVariant(new ProductVariant(product, "SKU-A", "Black", "9",
                new BigDecimal("525.00")));
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertEquals(new BigDecimal("525.00"),
                detail.variants().getFirst().price());
        assertEquals(new BigDecimal("525.00"),
                detail.variants().getFirst().effectivePrice());
        assertEquals("Black", detail.variants().getFirst().colour());
        assertEquals("9", detail.variants().getFirst().size());
    }

    @Test
    void getProductBySlug_sortsImagesBySortOrderAndPreservesMetadata() {
        Product product = product();
        product.addImage(new ProductImage(product, "https://example.test/last.png",
                "Last image", 20, false));
        product.addImage(new ProductImage(product, "https://example.test/first.png",
                "First image", 1, true));
        givenProductBySlug("safety-boots", product);

        ProductDetailResponse detail = service.getProductBySlug("safety-boots");

        assertEquals(List.of("https://example.test/first.png", "https://example.test/last.png"),
                detail.images().stream().map(i -> i.imageUrl()).toList());
        assertEquals("First image", detail.images().getFirst().altText());
        assertEquals(1, detail.images().getFirst().sortOrder());
        assertTrue(detail.images().getFirst().primaryImage());
        assertFalse(detail.images().getLast().primaryImage());
    }
}
