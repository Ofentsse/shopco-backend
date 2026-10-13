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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminProductServiceTest {

    @Mock private ProductRepository productRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private ProductVariantRepository productVariantRepository;
    @InjectMocks private AdminProductService service;

    private static final BigDecimal BASE_PRICE = new BigDecimal("199.99");

    private CreateProductRequest request(
            String name,
            String slug,
            String description,
            Set<UUID> categories,
            List<CreateVariantRequest> variants,
            List<CreateProductImageRequest> images) {
        return new CreateProductRequest(
                name, slug, description, BASE_PRICE, categories, variants, images);
    }

    private CreateProductRequest minimalRequest() {
        return request("  Hoodie  ", "  HOODIE-123  ", null, null, null, null);
    }

    private void saveProductUnchanged() {
        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, Product.class));
    }

    private Product savedProduct() {
        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        return captor.getValue();
    }

    private CreateVariantRequest variant(String sku, String colour, String size, String price) {
        return new CreateVariantRequest(
                sku, colour, size, price == null ? null : new BigDecimal(price));
    }

    private CreateProductImageRequest image(String url, String alt, int sortOrder, boolean primary) {
        return new CreateProductImageRequest(url, alt, sortOrder, primary);
    }

    @Test
    void createProduct_trimsNameAndNormalizesSlug() {
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(minimalRequest());

        verify(productRepository).existsBySlug("hoodie-123");
        Product saved = savedProduct();
        assertEquals("Hoodie", saved.getName());
        assertEquals("hoodie-123", saved.getSlug());
        assertEquals(BASE_PRICE, saved.getBasePrice());
        assertEquals("ZAR", response.currency());
        assertEquals(0, response.variantCount());
        assertEquals(0, response.imageCount());
    }

    @Test
    void createProduct_rejectsExistingNormalizedSlugBeforeOtherChecks() {
        when(productRepository.existsBySlug("hoodie-123")).thenReturn(true);
        CreateProductRequest req = request("Hoodie", " HOODIE-123 ", null,
                null, List.of(variant("SKU-1", null, null, null)), null);

        assertThrows(ProductSlugAlreadyExistsException.class,
                () -> service.createProduct(req));

        verify(productRepository, never()).save(any(Product.class));
        verifyNoInteractions(productVariantRepository, categoryRepository);
    }

    @Test
    void createProduct_trimsNonBlankDescription() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", "  Warm winter wear  ",
                null, null, null));

        assertEquals("Warm winter wear", savedProduct().getDescription());
    }

    @Test
    void createProduct_convertsBlankDescriptionToNull() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", "   ",
                null, null, null));

        assertNull(savedProduct().getDescription());
    }

    @Test
    void createProduct_preservesNullDescription() {
        saveProductUnchanged();

        service.createProduct(minimalRequest());

        assertNull(savedProduct().getDescription());
    }

    @Test
    void createProduct_associatesCategoriesById() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Category one = new Category("Shoes", "shoes", null);
        Category two = new Category("Clothing", "clothing", null);
        when(categoryRepository.findById(first)).thenReturn(Optional.of(one));
        when(categoryRepository.findById(second)).thenReturn(Optional.of(two));
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null,
                Set.of(first, second), null, null));

        assertEquals(Set.of(one, two), savedProduct().getCategories());
    }

    @Test
    void createProduct_rejectsMissingCategoryWithoutSaving() {
        UUID id = UUID.randomUUID();
        when(categoryRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(CategoryNotFoundException.class,
                () -> service.createProduct(request("Hoodie", "hoodie-123", null,
                        Set.of(id), null, null)));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void createProduct_emptyCategorySetAddsNoCategories() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null,
                Set.of(), null, null));

        assertTrue(savedProduct().getCategories().isEmpty());
        verifyNoInteractions(categoryRepository);
    }

    @Test
    void createProduct_normalizesSkuAndVariantProperties() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null, null,
                List.of(variant("  red-m ", "  Red  ", "  Medium  ", "219.50")), null));

        verify(productVariantRepository).existsBySku("RED-M");
        Product saved = savedProduct();
        assertEquals(1, saved.getVariants().size());
        ProductVariant result = saved.getVariants().get(0);
        assertSame(saved, result.getProduct());
        assertEquals("RED-M", result.getSku());
        assertEquals("Red", result.getColour());
        assertEquals("Medium", result.getSize());
        assertEquals(new BigDecimal("219.50"), result.getPrice());
    }

    @Test
    void createProduct_rejectsDuplicateSkuWithinRequest() {
        CreateProductRequest req = request("Hoodie", "hoodie-123", null, null,
                List.of(variant("  red-m  ", null, null, null),
                        variant("RED-M", null, null, null)), null);

        assertThrows(ProductSkuAlreadyExistsException.class,
                () -> service.createProduct(req));

        verify(productVariantRepository, times(1)).existsBySku("RED-M");
        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void createProduct_rejectsSkuAlreadyInRepository() {
        when(productVariantRepository.existsBySku("EXISTING"))
                .thenReturn(true);

        assertThrows(ProductSkuAlreadyExistsException.class,
                () -> service.createProduct(request("Hoodie", "hoodie-123", null, null,
                        List.of(variant(" existing ", null, null, null)), null)));

        verify(productRepository, never()).save(any(Product.class));
    }

    @Test
    void createProduct_acceptsDistinctVariantSkus() {
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(request(
                "Hoodie", "hoodie-123", null, null,
                List.of(variant("red-s", null, null, null),
                        variant("blue-m", null, null, null)), null));

        Product saved = savedProduct();
        assertEquals(2, response.variantCount());
        assertEquals(Set.of("RED-S", "BLUE-M"),
                Set.of(saved.getVariants().get(0).getSku(),
                        saved.getVariants().get(1).getSku()));
    }

    @Test
    void createProduct_convertsBlankVariantDetailsToNull() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null, null,
                List.of(variant("basic", "   ", "  ", null)), null));

        ProductVariant result = savedProduct().getVariants().get(0);
        assertNull(result.getColour());
        assertNull(result.getSize());
        assertNull(result.getPrice());
    }

    @Test
    void createProduct_keepsNullVariantDetails() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null, null,
                List.of(variant("basic", null, null, null)), null));

        ProductVariant result = savedProduct().getVariants().get(0);
        assertNull(result.getColour());
        assertNull(result.getSize());
    }

    @Test
    void createProduct_emptyVariantListDoesNotQuerySkuRepository() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null, null,
                List.of(), null));

        assertTrue(savedProduct().getVariants().isEmpty());
        verifyNoInteractions(productVariantRepository);
    }

    @Test
    void createProduct_normalizesImageUrlAndAltText() {
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(request(
                "Hoodie", "hoodie-123", null, null, null,
                List.of(image("  https://example.com/a.jpg  ", "  Front view  ", 2, true))));

        Product saved = savedProduct();
        ProductImage result = saved.getImages().get(0);
        assertEquals("https://example.com/a.jpg", result.getImageUrl());
        assertEquals("Front view", result.getAltText());
        assertEquals(2, result.getSortOrder());
        assertTrue(result.isPrimaryImage());
        assertEquals(1, response.imageCount());
    }

    @Test
    void createProduct_convertsBlankImageAltTextToNull() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null,
                null, null, List.of(image("https://example.com/b.jpg", "   ", 0, false))));

        ProductImage result = savedProduct().getImages().get(0);
        assertNull(result.getAltText());
        assertFalse(result.isPrimaryImage());
    }

    @Test
    void createProduct_keepsNullImageAltText() {
        saveProductUnchanged();

        service.createProduct(request("Hoodie", "hoodie-123", null,
                null, null, List.of(image("https://example.com/b.jpg", null, 0, false))));

        assertNull(savedProduct().getImages().get(0).getAltText());
    }

    @Test
    void createProduct_emptyImageListAddsNoImages() {
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(request(
                "Hoodie", "hoodie-123", null, null, null, List.of()));

        assertEquals(0, response.imageCount());
        assertTrue(savedProduct().getImages().isEmpty());
    }

    @Test
    void createProduct_acceptsMultipleImages() {
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(request(
                "Hoodie", "hoodie-123", null, null, null,
                List.of(image("https://example.com/front.jpg", "front", 0, true),
                        image("https://example.com/back.jpg", "back", 1, false))));

        assertEquals(2, response.imageCount());
        assertEquals(2, savedProduct().getImages().size());
    }

    @Test
    void createProduct_combinesCategoriesVariantsAndImages() {
        UUID categoryId = UUID.randomUUID();
        Category category = new Category("Clothing", "clothing", null);
        when(categoryRepository.findById(categoryId)).thenReturn(Optional.of(category));
        saveProductUnchanged();

        CreateProductResponse response = service.createProduct(request(
                "Hoodie", "hoodie-123", "  A warm hoodie  ", Set.of(categoryId),
                List.of(variant("black-l", "Black", "L", "220.00")),
                List.of(image("https://example.com/front.jpg", "Front", 0, true))));

        Product saved = savedProduct();
        assertEquals("A warm hoodie", saved.getDescription());
        assertTrue(saved.getCategories().contains(category));
        assertEquals(1, saved.getVariants().size());
        assertEquals(1, saved.getImages().size());
        assertEquals(1, response.variantCount());
        assertEquals(1, response.imageCount());
        verify(productRepository, times(1)).save(any(Product.class));
    }
}
