package com.shopco.admin.inventory.application;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.admin.inventory.api.AdminInventoryResponse;
import com.shopco.admin.inventory.api.InventoryAdjustmentRequest;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.InvalidInventoryAdjustmentException;
import com.shopco.shared.exception.InventoryAdjustmentConflictException;
import com.shopco.shared.exception.InventoryNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInventoryServiceTest {

    private static final UUID VARIANT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID INVENTORY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String SKU = "SHOP-001";
    private static final String ACTOR = "admin@shopco.test";
    private static final String REQUEST_ID = "test-request-001";

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private AdminAuditService auditService;

    @InjectMocks
    private AdminInventoryService service;

    private Inventory inventory(int quantityOnHand, int reorderLevel) {
        ProductVariant variant = mock(ProductVariant.class);
        lenient().when(variant.getId()).thenReturn(VARIANT_ID);
        lenient().when(variant.getSku()).thenReturn(SKU);
        Inventory inventory = new Inventory(variant, quantityOnHand, reorderLevel);
        ReflectionTestUtils.setField(inventory, "id", INVENTORY_ID);
        return inventory;
    }

    private void existingInventoryForAdjustment(Inventory inventory) {
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.of(inventory));
    }

    private void saveReturns(Inventory inventory) {
        when(inventoryRepository.saveAndFlush(inventory)).thenReturn(inventory);
    }

    @Test
    void findAll_returnsMappedInventories() {
        Pageable pageable = PageRequest.of(0, 10);
        Inventory inStock = inventory(12, 3);
        when(inventoryRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(inStock), pageable, 1));

        Page<AdminInventoryResponse> result = service.findAll(pageable);

        assertEquals(1, result.getTotalElements());
        AdminInventoryResponse response = result.getContent().getFirst();
        assertEquals(INVENTORY_ID, response.inventoryId());
        assertEquals(VARIANT_ID, response.variantId());
        assertEquals(SKU, response.sku());
        assertEquals(12, response.quantityOnHand());
        assertEquals(12, response.availableQuantity());
        assertFalse(response.lowStock());
    }

    @Test
    void findAll_returnsEmptyPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        assertTrue(service.findAll(pageable).isEmpty());
    }

    @Test
    void findLowStock_returnsMappedLowStockInventories() {
        Pageable pageable = PageRequest.of(0, 10);
        Inventory lowStock = inventory(2, 5);
        when(inventoryRepository.findLowStock(pageable))
                .thenReturn(new PageImpl<>(List.of(lowStock), pageable, 1));

        Page<AdminInventoryResponse> result = service.findLowStock(pageable);

        assertEquals(1, result.getTotalElements());
        assertTrue(result.getContent().getFirst().lowStock());
        assertEquals(2, result.getContent().getFirst().availableQuantity());
    }

    @Test
    void findLowStock_returnsEmptyPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(inventoryRepository.findLowStock(pageable)).thenReturn(Page.empty(pageable));

        assertTrue(service.findLowStock(pageable).isEmpty());
    }

    @Test
    void findByVariantId_mapsInventoryAndReservations() {
        Inventory current = inventory(15, 5);
        current.reserve(4);
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.of(current));

        AdminInventoryResponse result = service.findByVariantId(VARIANT_ID);

        assertEquals(15, result.quantityOnHand());
        assertEquals(4, result.quantityReserved());
        assertEquals(11, result.availableQuantity());
        assertFalse(result.lowStock());
        assertEquals(VARIANT_ID, result.variantId());
    }

    @Test
    void findByVariantId_rejectsUnknownVariant() {
        when(inventoryRepository.findByVariantId(VARIANT_ID)).thenReturn(Optional.empty());

        assertThrows(InventoryNotFoundException.class,
                () -> service.findByVariantId(VARIANT_ID));
    }

    @Test
    void adjust_positiveDelta_updatesStockAndWritesAudit() {
        Inventory current = inventory(10, 3);
        existingInventoryForAdjustment(current);
        saveReturns(current);

        AdminInventoryResponse result = service.adjust(
                VARIANT_ID, new InventoryAdjustmentRequest(5, "Restock"), ACTOR, REQUEST_ID);

        assertEquals(15, current.getQuantityOnHand());
        assertEquals(15, result.quantityOnHand());
        assertEquals(15, result.availableQuantity());
        verify(inventoryRepository).saveAndFlush(current);

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(eq(ACTOR), eq("ADMIN_INVENTORY_ADJUSTED"),
                eq("INVENTORY"), eq(INVENTORY_ID.toString()), details.capture(), eq(REQUEST_ID));
        assertTrue(details.getValue().contains("delta=5"));
        assertTrue(details.getValue().contains("onHandBefore=10"));
        assertTrue(details.getValue().contains("onHandAfter=15"));
        assertTrue(details.getValue().contains("reason=Restock"));
    }

    @Test
    void adjust_negativeDelta_preservesReservedStockAndWritesAudit() {
        Inventory current = inventory(10, 3);
        current.reserve(3);
        existingInventoryForAdjustment(current);
        saveReturns(current);

        AdminInventoryResponse result = service.adjust(
                VARIANT_ID, new InventoryAdjustmentRequest(-5, "Damaged units"), ACTOR, REQUEST_ID);

        assertEquals(5, result.quantityOnHand());
        assertEquals(3, result.quantityReserved());
        assertEquals(2, result.availableQuantity());
        verify(auditService).record(eq(ACTOR), eq("ADMIN_INVENTORY_ADJUSTED"),
                eq("INVENTORY"), eq(INVENTORY_ID.toString()),
                contains("delta=-5"), eq(REQUEST_ID));
    }

    @Test
    void adjust_allowsQuantityToEqualReservedQuantity() {
        Inventory current = inventory(10, 3);
        current.reserve(4);
        existingInventoryForAdjustment(current);
        saveReturns(current);

        AdminInventoryResponse result = service.adjust(
                VARIANT_ID, new InventoryAdjustmentRequest(-6, "Cycle count"), ACTOR, REQUEST_ID);

        assertEquals(4, result.quantityOnHand());
        assertEquals(4, result.quantityReserved());
        assertEquals(0, result.availableQuantity());
        assertTrue(result.lowStock());
    }

    @Test
    void adjust_rejectsMissingDeltaBeforeRepositoryAccess() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(null, "Restock"), ACTOR, REQUEST_ID));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void adjust_rejectsZeroDeltaBeforeRepositoryAccess() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(0, "Restock"), ACTOR, REQUEST_ID));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void adjust_rejectsNullReasonBeforeRepositoryAccess() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(1, null), ACTOR, REQUEST_ID));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void adjust_rejectsBlankReasonBeforeRepositoryAccess() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(1, " \t "), ACTOR, REQUEST_ID));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void adjust_normalizesAuditReason() {
        Inventory current = inventory(5, 1);
        existingInventoryForAdjustment(current);
        saveReturns(current);

        service.adjust(VARIANT_ID,
                new InventoryAdjustmentRequest(1, "  damaged\npackaging\r  "), ACTOR, REQUEST_ID);

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(eq(ACTOR), eq("ADMIN_INVENTORY_ADJUSTED"),
                eq("INVENTORY"), eq(INVENTORY_ID.toString()), details.capture(), eq(REQUEST_ID));
        assertTrue(details.getValue().contains("reason=damaged packaging"));
        assertFalse(details.getValue().contains("\n"));
        assertFalse(details.getValue().contains("\r"));
    }

    @Test
    void adjust_rejectsMissingInventoryWithoutAudit() {
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.empty());

        assertThrows(InventoryNotFoundException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(3, "Restock"), ACTOR, REQUEST_ID));
        verify(inventoryRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void adjust_rejectsReductionBelowReservedStockWithoutSavingOrAuditing() {
        Inventory current = inventory(10, 3);
        current.reserve(7);
        existingInventoryForAdjustment(current);

        assertThrows(InventoryAdjustmentConflictException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(-4, "Stock loss"), ACTOR, REQUEST_ID));
        assertEquals(10, current.getQuantityOnHand());
        verify(inventoryRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void adjust_rejectsArithmeticOverflowWithoutSavingOrAuditing() {
        Inventory current = inventory(10, 3);
        existingInventoryForAdjustment(current);

        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.adjust(VARIANT_ID,
                        new InventoryAdjustmentRequest(Integer.MAX_VALUE, "Restock"), ACTOR, REQUEST_ID));
        assertEquals(10, current.getQuantityOnHand());
        verify(inventoryRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }
}
