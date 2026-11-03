package com.shopco.catalog.application;

import com.shopco.catalog.api.CategoryResponse;
import com.shopco.catalog.domain.Category;
import com.shopco.catalog.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    @Mock
    private CategoryRepository categoryRepository;

    @InjectMocks
    private CategoryService service;

    private static Category category(
            UUID id,
            String name,
            String slug,
            String description,
            Instant createdAt) {

        Category category = mock(Category.class);
        when(category.getId()).thenReturn(id);
        when(category.getName()).thenReturn(name);
        when(category.getSlug()).thenReturn(slug);
        when(category.getDescription()).thenReturn(description);
        when(category.getCreatedAt()).thenReturn(createdAt);
        return category;
    }

    @Test
    void getCategories_returnsEmptyListWhenNoActiveCategoriesExist() {
        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of());

        List<CategoryResponse> result = service.getCategories();

        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(categoryRepository).findAllByActiveTrueOrderByNameAsc();
        verifyNoMoreInteractions(categoryRepository);
    }

    @Test
    void getCategories_mapsAllCategoryResponseFields() {
        UUID id = UUID.randomUUID();
        Instant createdAt = Instant.parse("2026-10-01T10:30:00Z");
        Category electronics = category(
                id,
                "Electronics",
                "electronics",
                "Electronic products",
                createdAt);

        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of(electronics));

        List<CategoryResponse> result = service.getCategories();

        assertEquals(1, result.size());
        CategoryResponse response = result.getFirst();
        assertAll(
                () -> assertEquals(id, response.id()),
                () -> assertEquals("Electronics", response.name()),
                () -> assertEquals("electronics", response.slug()),
                () -> assertEquals("Electronic products", response.description()),
                () -> assertEquals(createdAt, response.createdAt()));
        verify(categoryRepository).findAllByActiveTrueOrderByNameAsc();
    }

    @Test
    void getCategories_preservesOrderReturnedByRepository() {
        Category clothing = category(
                UUID.randomUUID(), "Clothing", "clothing", "Apparel", Instant.EPOCH);
        Category electronics = category(
                UUID.randomUUID(), "Electronics", "electronics", "Devices", Instant.EPOCH);
        Category home = category(
                UUID.randomUUID(), "Home", "home", "Household", Instant.EPOCH);

        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of(clothing, electronics, home));

        List<CategoryResponse> result = service.getCategories();

        assertEquals(3, result.size());
        assertEquals(
                List.of("Clothing", "Electronics", "Home"),
                result.stream().map(CategoryResponse::name).toList());
        verify(categoryRepository).findAllByActiveTrueOrderByNameAsc();
    }

    @Test
    void getCategories_preservesNullDescription() {
        Category category = category(
                UUID.randomUUID(), "Books", "books", null, Instant.EPOCH);
        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of(category));

        CategoryResponse result = service.getCategories().getFirst();

        assertEquals("Books", result.name());
        assertNull(result.description());
    }

    @Test
    void getCategories_mapsNullIdAndTimestampWithoutInventingValues() {
        Category category = category(
                null, "Draft", "draft", "Unsaved category", null);
        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of(category));

        CategoryResponse result = service.getCategories().getFirst();

        assertNull(result.id());
        assertNull(result.createdAt());
        assertEquals("draft", result.slug());
    }

    @Test
    void getCategories_doesNotDropCategoriesWithSameDisplayName() {
        Category first = category(
                UUID.randomUUID(), "Accessories", "accessories-one", null, Instant.EPOCH);
        Category second = category(
                UUID.randomUUID(), "Accessories", "accessories-two", null, Instant.EPOCH);
        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenReturn(List.of(first, second));

        List<CategoryResponse> result = service.getCategories();

        assertEquals(2, result.size());
        assertEquals("accessories-one", result.get(0).slug());
        assertEquals("accessories-two", result.get(1).slug());
    }

    @Test
    void getCategories_propagatesRepositoryErrors() {
        IllegalStateException failure = new IllegalStateException("Database unavailable");
        when(categoryRepository.findAllByActiveTrueOrderByNameAsc())
                .thenThrow(failure);

        IllegalStateException thrown = assertThrows(
                IllegalStateException.class, service::getCategories);

        assertSame(failure, thrown);
        verify(categoryRepository).findAllByActiveTrueOrderByNameAsc();
    }
}
