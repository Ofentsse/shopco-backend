package com.shopco.inventory.application;

import com.shopco.catalog.domain.ProductVariant;
import com.shopco.catalog.repository.ProductVariantRepository;
import com.shopco.inventory.api.InventoryResponse;
import com.shopco.inventory.api.SetStockRequest;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.ProductVariantNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the legacy administrative inventory read/set-stock service.
 * No database, Docker, or Spring application context is required.
 *
 * Note: @Valid constraints on SetStockRequest are enforced at the HTTP
 * boundary; tests here cover the actual InventoryService and domain behavior.
 */
@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    private static final UUID VARIANT_ID = UUID.fromString("00000000-0000-0000-0000-000000000151");
    private static final String SKU = "SHOPCO-SKU-151";

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private ProductVariantRepository productVariantRepository;

    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(inventoryRepository, productVariantRepository);
    }

    @Test
    void setStock_updatesExistingInventoryAndReturnsUpdatedFields() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 10, 2);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse result = service.setStock(VARIANT_ID, new SetStockRequest(18, 5));

        assertEquals(18, inventory.getQuantityOnHand());
        assertEquals(5, inventory.getReorderLevel());
        assertEquals(VARIANT_ID, result.variantId());
        assertEquals(SKU, result.sku());
        assertEquals(18, result.quantityOnHand());
        assertEquals(0, result.quantityReserved());
        assertEquals(18, result.availableQuantity());
        assertEquals(5, result.reorderLevel());
        assertFalse(result.lowStock());
        verify(inventoryRepository).save(same(inventory));
    }

    @Test
    void setStock_createsInventoryForVariantWithoutAnInventoryRecord() {
        ProductVariant variant = variantWithIdentity();
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(15, 4));

        assertEquals(VARIANT_ID, response.variantId());
        assertEquals(SKU, response.sku());
        assertEquals(15, response.quantityOnHand());
        assertEquals(0, response.quantityReserved());
        assertEquals(15, response.availableQuantity());
        assertEquals(4, response.reorderLevel());
        verify(inventoryRepository).save(argThat(i ->
                i.getVariant() == variant && i.getQuantityOnHand() == 15
                        && i.getQuantityReserved() == 0 && i.getReorderLevel() == 4));
    }

    @Test
    void setStock_preservesReservedStockWhenIncreasingOnHandQuantity() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 12, 3);
        inventory.reserve(5);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(20, 3));

        assertEquals(5, inventory.getQuantityReserved());
        assertEquals(20, inventory.getQuantityOnHand());
        assertEquals(5, response.quantityReserved());
        assertEquals(15, response.availableQuantity());
        verify(inventoryRepository).save(same(inventory));
    }

    @Test
    void setStock_allowsOnHandQuantityToEqualReservedQuantity() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 12, 0);
        inventory.reserve(5);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(5, 0));

        assertEquals(5, response.quantityOnHand());
        assertEquals(5, response.quantityReserved());
        assertEquals(0, response.availableQuantity());
        assertTrue(response.lowStock());
    }

    @Test
    void setStock_rejectsQuantityBelowAlreadyReservedStock() {
        ProductVariant variant = mock(ProductVariant.class);
        Inventory inventory = new Inventory(variant, 12, 2);
        inventory.reserve(6);
        givenExistingInventory(variant, inventory);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(5, 2)));

        assertEquals("Stock cannot be lower than reserved quantity.", exception.getMessage());
        assertEquals(12, inventory.getQuantityOnHand());
        assertEquals(6, inventory.getQuantityReserved());
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    void setStock_rejectsNegativeStockOnANewInventoryRecord() {
        ProductVariant variant = mock(ProductVariant.class);
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(-1, 0)));

        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    @Test
    void setStock_allowsZeroStockWhenNothingIsReserved() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 10, 2);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(0, 0));

        assertEquals(0, response.quantityOnHand());
        assertEquals(0, response.availableQuantity());
        assertTrue(response.lowStock());
    }

    @Test
    void setStock_marksLowStockWhenAvailableEqualsReorderLevel() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 15, 1);
        inventory.reserve(4);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(10, 6));

        assertEquals(6, response.availableQuantity());
        assertEquals(6, response.reorderLevel());
        assertTrue(response.lowStock());
    }

    @Test
    void setStock_doesNotMarkLowStockWhenAvailableExceedsReorderLevel() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 15, 1);
        inventory.reserve(4);
        givenExistingInventory(variant, inventory);
        saveReturnsItsArgument();

        InventoryResponse response = service.setStock(VARIANT_ID, new SetStockRequest(11, 6));

        assertEquals(7, response.availableQuantity());
        assertFalse(response.lowStock());
    }

    @Test
    void setStock_throwsWhenProductVariantDoesNotExist() {
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.empty());

        ProductVariantNotFoundException exception = assertThrows(
                ProductVariantNotFoundException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(5, 2)));

        assertTrue(exception.getMessage().contains(VARIANT_ID.toString()));
        verifyNoInteractions(inventoryRepository);
    }

    @Test
    void setStock_propagatesRepositorySaveFailure() {
        ProductVariant variant = mock(ProductVariant.class);
        Inventory inventory = new Inventory(variant, 10, 2);
        givenExistingInventory(variant, inventory);
        RuntimeException failure = new IllegalStateException("database unavailable");
        when(inventoryRepository.save(same(inventory))).thenThrow(failure);

        RuntimeException actual = assertThrows(RuntimeException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(11, 3)));

        assertSame(failure, actual);
    }

    @Test
    void getInventory_mapsSkuStockLevelsAndUpdatedTimestamp() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 20, 8);
        inventory.reserve(13);
        Instant updatedAt = Instant.parse("2026-10-01T10:00:00Z");
        ReflectionTestUtils.setField(inventory, "updatedAt", updatedAt);
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.of(inventory));

        InventoryResponse result = service.getInventory(VARIANT_ID);

        assertEquals(VARIANT_ID, result.variantId());
        assertEquals(SKU, result.sku());
        assertEquals(20, result.quantityOnHand());
        assertEquals(13, result.quantityReserved());
        assertEquals(7, result.availableQuantity());
        assertEquals(8, result.reorderLevel());
        assertTrue(result.lowStock());
        assertEquals(updatedAt, result.updatedAt());
        verify(inventoryRepository, never()).save(any(Inventory.class));
        verifyNoInteractions(productVariantRepository);
    }

    @Test
    void getInventory_returnsNotLowStockWhenAvailableExceedsThreshold() {
        ProductVariant variant = variantWithIdentity();
        Inventory inventory = new Inventory(variant, 20, 5);
        inventory.reserve(2);
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.of(inventory));

        InventoryResponse result = service.getInventory(VARIANT_ID);

        assertEquals(18, result.availableQuantity());
        assertFalse(result.lowStock());
        verifyNoInteractions(productVariantRepository);
    }

    @Test
    void getInventory_throwsWhenInventoryRecordIsMissing() {
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());

        ProductVariantNotFoundException exception = assertThrows(
                ProductVariantNotFoundException.class,
                () -> service.getInventory(VARIANT_ID));

        assertTrue(exception.getMessage().contains(VARIANT_ID.toString()));
        verifyNoInteractions(productVariantRepository);
        verify(inventoryRepository, never()).save(any(Inventory.class));
    }

    private ProductVariant variantWithIdentity() {
        ProductVariant variant = mock(ProductVariant.class);
        when(variant.getId()).thenReturn(VARIANT_ID);
        when(variant.getSku()).thenReturn(SKU);
        return variant;
    }

    private void givenExistingInventory(ProductVariant variant, Inventory inventory) {
        when(productVariantRepository.findById(VARIANT_ID)).thenReturn(Optional.of(variant));
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.of(inventory));
    }

    private void saveReturnsItsArgument() {
        when(inventoryRepository.save(any(Inventory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0, Inventory.class));
    }
}
