package com.shopco.catalog.application;

import com.shopco.catalog.api.CategoryResponse;
import com.shopco.catalog.api.admin.CreateCategoryRequest;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.repository.CategoryRepository;
import com.shopco.shared.exception.CategoryAlreadyExistsException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminCategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private AdminCategoryService service;

    private CreateCategoryRequest request(String name, String slug, String description) {
        return new CreateCategoryRequest(name, slug, description);
    }

    private void saveCategoryUnchanged() {
        when(categoryRepository.save(any(Category.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, Category.class));
    }

    private Category capturedCategory() {
        ArgumentCaptor<Category> captor = ArgumentCaptor.forClass(Category.class);
        verify(categoryRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void createCategory_trimsNameAndLowercasesSlug() {
        saveCategoryUnchanged();

        CategoryResponse response = service.createCategory(
                request("  Electronics  ", "  ELECTRONICS  ", null));

        verify(categoryRepository).existsByNameIgnoreCase("Electronics");
        verify(categoryRepository).existsBySlug("electronics");
        assertEquals("Electronics", response.name());
        assertEquals("electronics", response.slug());
        assertEquals("Electronics", capturedCategory().getName());
    }

    @Test
    void createCategory_trimsNonBlankDescription() {
        saveCategoryUnchanged();

        CategoryResponse response = service.createCategory(
                request("Electronics", "electronics", "  Devices and accessories  "));

        assertEquals("Devices and accessories", response.description());
        assertEquals("Devices and accessories", capturedCategory().getDescription());
    }

    @Test
    void createCategory_convertsBlankDescriptionToNull() {
        saveCategoryUnchanged();

        CategoryResponse response = service.createCategory(
                request("Electronics", "electronics", "    "));

        assertNull(response.description());
        assertNull(capturedCategory().getDescription());
    }

    @Test
    void createCategory_convertsWhitespaceOnlyDescriptionToNull() {
        saveCategoryUnchanged();

        CategoryResponse response = service.createCategory(
                request("Electronics", "electronics", "\t  \n  "));

        assertNull(response.description());
        assertNull(capturedCategory().getDescription());
    }

    @Test
    void createCategory_preservesNullDescription() {
        saveCategoryUnchanged();

        CategoryResponse response = service.createCategory(
                request("Electronics", "electronics", null));

        assertNull(response.description());
        assertNull(capturedCategory().getDescription());
    }

    @Test
    void createCategory_preservesInternalDescriptionWhitespace() {
        saveCategoryUnchanged();

        service.createCategory(request("Electronics", "electronics",
                "  Cameras  and  audio  "));

        assertEquals("Cameras  and  audio", capturedCategory().getDescription());
    }

    @Test
    void createCategory_preservesNameCapitalization() {
        saveCategoryUnchanged();

        service.createCategory(request("  Home & Living  ", "HOME-LIVING", null));

        Category saved = capturedCategory();
        assertEquals("Home & Living", saved.getName());
        assertEquals("home-living", saved.getSlug());
    }

    @Test
    void createCategory_lowercasesAccentedSlug() {
        saveCategoryUnchanged();

        service.createCategory(request("Café", "  CAFÉ-ÉTÉ  ", null));

        verify(categoryRepository).existsBySlug("café-été");
        assertEquals("café-été", capturedCategory().getSlug());
    }

    @Test
    void createCategory_rejectsDuplicateNameAfterTrimming() {
        when(categoryRepository.existsByNameIgnoreCase("Electronics"))
                .thenReturn(true);

        CategoryAlreadyExistsException error = assertThrows(
                CategoryAlreadyExistsException.class,
                () -> service.createCategory(request("  Electronics  ", "new-category", null)));

        assertTrue(error.getMessage().contains("Electronics"));
        verify(categoryRepository, never()).existsBySlug(any());
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void createCategory_rejectsDuplicateNormalizedSlug() {
        when(categoryRepository.existsBySlug("electronics"))
                .thenReturn(true);

        CategoryAlreadyExistsException error = assertThrows(
                CategoryAlreadyExistsException.class,
                () -> service.createCategory(request("Gadgets", "  ELECTRONICS  ", null)));

        assertTrue(error.getMessage().contains("electronics"));
        verify(categoryRepository).existsByNameIgnoreCase("Gadgets");
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void createCategory_stopsAtNameConflictBeforeCheckingSlug() {
        when(categoryRepository.existsByNameIgnoreCase("Clothing"))
                .thenReturn(true);

        assertThrows(CategoryAlreadyExistsException.class,
                () -> service.createCategory(request("Clothing", "clothing", null)));

        verify(categoryRepository).existsByNameIgnoreCase("Clothing");
        verify(categoryRepository, never()).existsBySlug(any());
        verify(categoryRepository, never()).save(any(Category.class));
    }

    @Test
    void createCategory_returnsValuesFromSavedEntity() {
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-10-13T10:00:00Z");
        Category persisted = mock(Category.class);

        when(persisted.getId()).thenReturn(id);
        when(persisted.getName()).thenReturn("Saved Name");
        when(persisted.getSlug()).thenReturn("saved-slug");
        when(persisted.getDescription()).thenReturn("Saved description");
        when(persisted.getCreatedAt()).thenReturn(createdAt);
        when(categoryRepository.save(any(Category.class))).thenReturn(persisted);

        CategoryResponse response = service.createCategory(
                request("Input Name", "input-slug", "Input description"));

        assertEquals(id, response.id());
        assertEquals("Saved Name", response.name());
        assertEquals("saved-slug", response.slug());
        assertEquals("Saved description", response.description());
        assertEquals(createdAt, response.createdAt());
    }
}
