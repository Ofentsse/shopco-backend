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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuditedStockSetService {

    private static final String AUDIT_ACTION = "ADMIN_INVENTORY_STOCK_SET";
    private static final String AUDIT_RESOURCE = "INVENTORY";
    private static final String LEGACY_REASON = "NOT_PROVIDED_LEGACY_REQUEST";

    private final InventoryRepository inventoryRepository;
    private final EntityManager entityManager;
    private final AdminAuditService auditService;

    public AuditedStockSetService(
            InventoryRepository inventoryRepository,
            EntityManager entityManager,
            AdminAuditService auditService
    ) {
        this.inventoryRepository = inventoryRepository;
        this.entityManager = entityManager;
        this.auditService = auditService;
    }

    @Transactional
    public InventoryResponse setStock(
            UUID variantId,
            SetStockRequest request,
            String actorEmail,
            String requestId,
            String reason
    ) {
        validate(request);

        // For existing inventory, lock the same row used by checkout and admin adjustments.
        Inventory inventory = inventoryRepository
                .findByVariantIdForUpdate(variantId)
                .orElse(null);

        if (inventory == null) {
            // A missing inventory row cannot be locked. Instead, lock its parent
            // variant before attempting creation, then recheck for a concurrent insert.
            ProductVariant variant = entityManager.find(
                    ProductVariant.class,
                    variantId,
                    LockModeType.PESSIMISTIC_WRITE
            );
            if (variant == null) {
                throw new ProductVariantNotFoundException(variantId);
            }

            inventory = inventoryRepository
                    .findByVariantIdForUpdate(variantId)
                    .orElseGet(() -> new Inventory(variant, 0, 0));
        }

        int onHandBefore = inventory.getQuantityOnHand();
        int reorderBefore = inventory.getReorderLevel();
        int reserved = inventory.getQuantityReserved();

        if (request.quantityOnHand() < reserved) {
            throw new InventoryAdjustmentConflictException(
                    "Stock cannot be set below the reserved quantity."
            );
        }

        inventory.setQuantityOnHand(request.quantityOnHand());
        inventory.setReorderLevel(request.reorderLevel());

        Inventory saved = inventoryRepository.saveAndFlush(inventory);

        String auditDetails = "variantId=" + saved.getVariant().getId()
                + "; sku=" + saved.getVariant().getSku()
                + "; onHandBefore=" + onHandBefore
                + "; onHandAfter=" + saved.getQuantityOnHand()
                + "; reserved=" + saved.getQuantityReserved()
                + "; reorderBefore=" + reorderBefore
                + "; reorderAfter=" + saved.getReorderLevel()
                + "; reason=" + normalizedReason(reason);

        // A failure to record the audit must roll back the stock change as well.
        auditService.record(
                actorEmail,
                AUDIT_ACTION,
                AUDIT_RESOURCE,
                saved.getId().toString(),
                auditDetails,
                requestId
        );

        return new InventoryResponse(
                saved.getVariant().getId(),
                saved.getVariant().getSku(),
                saved.getQuantityOnHand(),
                saved.getQuantityReserved(),
                saved.getAvailableQuantity(),
                saved.getReorderLevel(),
                saved.isLowStock(),
                saved.getUpdatedAt()
        );
    }

    private void validate(SetStockRequest request) {
        if (request == null
                || request.quantityOnHand() == null
                || request.reorderLevel() == null
                || request.quantityOnHand() < 0
                || request.reorderLevel() < 0) {
            throw new InvalidInventoryAdjustmentException(
                    "Stock quantity and reorder level must be non-negative."
            );
        }
    }

    private String normalizedReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return LEGACY_REASON;
        }
        return reason.trim()
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replace(';', ',');
    }
}
