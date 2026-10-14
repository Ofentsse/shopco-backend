package com.shopco.admin.inventory.application;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.catalog.domain.ProductVariant;
import com.shopco.inventory.api.InventoryResponse;
import com.shopco.inventory.api.SetStockRequest;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.InvalidInventoryAdjustmentException;
import com.shopco.shared.exception.InventoryAdjustmentConflictException;
import com.shopco.shared.exception.ProductVariantNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditedStockSetServiceTest {

    private static final UUID VARIANT_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID INVENTORY_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    @Mock private InventoryRepository inventoryRepository;
    @Mock private EntityManager entityManager;
    @Mock private AdminAuditService auditService;

    private AuditedStockSetService service;

    @BeforeEach
    void setUp() {
        service = new AuditedStockSetService(inventoryRepository, entityManager, auditService);
    }

    private Inventory inventory(int onHand, int reserved, int reorder) {
        ProductVariant variant = mock(ProductVariant.class);
        lenient().when(variant.getId()).thenReturn(VARIANT_ID);
        lenient().when(variant.getSku()).thenReturn("SKU-001");
        Inventory inventory = new Inventory(variant, onHand, reorder);
        if (reserved > 0) inventory.reserve(reserved);
        ReflectionTestUtils.setField(inventory, "id", INVENTORY_ID);
        return inventory;
    }

    private void existing(Inventory inventory) {
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.of(inventory));
        when(inventoryRepository.saveAndFlush(inventory)).thenReturn(inventory);
    }

    @Test
    void setStock_updatesBothQuantitiesAndRecordsAudit() {
        Inventory inventory = inventory(20, 4, 5);
        existing(inventory);

        InventoryResponse response = service.setStock(
                VARIANT_ID, new SetStockRequest(18, 7), "admin@shopco.test", "req-1", "Stocktake"
        );

        assertEquals(18, inventory.getQuantityOnHand());
        assertEquals(7, inventory.getReorderLevel());
        assertEquals(4, inventory.getQuantityReserved());
        assertEquals(14, inventory.getAvailableQuantity());
        assertNotNull(response);

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(
                eq("admin@shopco.test"), eq("ADMIN_INVENTORY_STOCK_SET"),
                eq("INVENTORY"), eq(INVENTORY_ID.toString()), details.capture(), eq("req-1")
        );
        assertTrue(details.getValue().contains("onHandBefore=20"));
        assertTrue(details.getValue().contains("onHandAfter=18"));
        assertTrue(details.getValue().contains("reorderAfter=7"));
        assertTrue(details.getValue().contains("reason=Stocktake"));
        verifyNoInteractions(entityManager);
    }

    @Test
    void setStock_rejectsLessStockThanAlreadyReserved() {
        Inventory inventory = inventory(20, 8, 5);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.of(inventory));

        assertThrows(InventoryAdjustmentConflictException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(7, 2),
                        "admin@shopco.test", null, "Stocktake"));
        verify(inventoryRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
        assertEquals(20, inventory.getQuantityOnHand());
    }

    @Test
    void setStock_preservesLegacyJsonContractWithoutAReasonHeader() {
        Inventory inventory = inventory(10, 0, 3);
        existing(inventory);

        service.setStock(VARIANT_ID, new SetStockRequest(12, 4), "admin", null, null);

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(eq("admin"), anyString(), anyString(),
                eq(INVENTORY_ID.toString()), details.capture(), isNull());
        assertTrue(details.getValue().contains("reason=NOT_PROVIDED_LEGACY_REQUEST"));
    }

    @Test
    void setStock_sanitizesNewlinesAndSemicolonsInReason() {
        Inventory inventory = inventory(10, 0, 3);
        existing(inventory);

        service.setStock(VARIANT_ID, new SetStockRequest(12, 4),
                "admin", "id", " Stocktake;\nchecked ");

        ArgumentCaptor<String> details = ArgumentCaptor.forClass(String.class);
        verify(auditService).record(anyString(), anyString(), anyString(), anyString(),
                details.capture(), anyString());
        assertTrue(details.getValue().contains("reason=Stocktake, checked"));
    }

    @Test
    void setStock_locksVariantWhenInventoryMustBeCreated() {
        ProductVariant variant = mock(ProductVariant.class);
        when(variant.getId()).thenReturn(VARIANT_ID);
        when(variant.getSku()).thenReturn("SKU-001");
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.empty());
        when(entityManager.find(ProductVariant.class, VARIANT_ID,
                LockModeType.PESSIMISTIC_WRITE)).thenReturn(variant);
        when(inventoryRepository.saveAndFlush(any(Inventory.class)))
                .thenAnswer(invocation -> {
                    Inventory created = invocation.getArgument(0);
                    ReflectionTestUtils.setField(created, "id", INVENTORY_ID);
                    return created;
                });

        service.setStock(VARIANT_ID, new SetStockRequest(5, 2), "admin", "req", "Initial stock");

        verify(inventoryRepository, times(2)).findByVariantIdForUpdate(VARIANT_ID);
        verify(inventoryRepository).saveAndFlush(argThat(i ->
                i.getQuantityOnHand() == 5 && i.getReorderLevel() == 2));
        verify(auditService).record(anyString(), anyString(), anyString(),
                eq(INVENTORY_ID.toString()), anyString(), anyString());
    }

    @Test
    void setStock_rechecksForInventoryAfterLockingVariant() {
        ProductVariant variant = mock(ProductVariant.class);
        Inventory insertedMeanwhile = inventory(9, 2, 1);
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.empty(), Optional.of(insertedMeanwhile));
        when(entityManager.find(ProductVariant.class, VARIANT_ID,
                LockModeType.PESSIMISTIC_WRITE)).thenReturn(variant);
        when(inventoryRepository.saveAndFlush(insertedMeanwhile))
                .thenReturn(insertedMeanwhile);

        service.setStock(VARIANT_ID, new SetStockRequest(12, 2), "admin", null, null);

        verify(inventoryRepository).saveAndFlush(same(insertedMeanwhile));
        assertEquals(12, insertedMeanwhile.getQuantityOnHand());
    }

    @Test
    void setStock_rejectsMissingProductVariant() {
        when(inventoryRepository.findByVariantIdForUpdate(VARIANT_ID))
                .thenReturn(Optional.empty());
        assertThrows(ProductVariantNotFoundException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(5, 2),
                        "admin", null, null));
        verify(inventoryRepository, never()).saveAndFlush(any());
        verifyNoInteractions(auditService);
    }

    @ParameterizedTest
    @CsvSource({"-1, 0", "1, -1"})
    void setStock_rejectsNegativeInputs(int quantity, int reorder) {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(quantity, reorder),
                        "admin", null, null));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void setStock_rejectsNullRequest() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.setStock(VARIANT_ID, null, "admin", null, null));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void setStock_rejectsNullFields() {
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(null, 0),
                        "admin", null, null));
        assertThrows(InvalidInventoryAdjustmentException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(0, null),
                        "admin", null, null));
        verifyNoInteractions(inventoryRepository, auditService);
    }

    @Test
    void setStock_propagatesAuditFailureSoTransactionCanRollBack() {
        Inventory inventory = inventory(10, 0, 2);
        existing(inventory);
        doThrow(new IllegalStateException("Audit unavailable"))
                .when(auditService).record(anyString(), anyString(), anyString(),
                        anyString(), anyString(), any());

        assertThrows(IllegalStateException.class,
                () -> service.setStock(VARIANT_ID, new SetStockRequest(12, 3),
                        "admin", "request", "Stocktake"));
    }
}
