package com.shopco.admin.inventory.application;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.admin.inventory.api.AdminInventoryResponse;
import com.shopco.admin.inventory.api.InventoryAdjustmentRequest;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.InvalidInventoryAdjustmentException;
import com.shopco.shared.exception.InventoryAdjustmentConflictException;
import com.shopco.shared.exception.InventoryNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminInventoryService {

    private static final String AUDIT_ACTION =
            "ADMIN_INVENTORY_ADJUSTED";

    private static final String AUDIT_RESOURCE =
            "INVENTORY";

    private final InventoryRepository
            inventoryRepository;

    private final AdminAuditService
            auditService;

    public AdminInventoryService(
            InventoryRepository inventoryRepository,
            AdminAuditService auditService
    ) {

        this.inventoryRepository =
                inventoryRepository;

        this.auditService =
                auditService;
    }

    @Transactional(readOnly = true)
    public Page<AdminInventoryResponse> findAll(
            Pageable pageable
    ) {

        return inventoryRepository
                .findAll(pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<AdminInventoryResponse> findLowStock(
            Pageable pageable
    ) {

        return inventoryRepository
                .findLowStock(pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdminInventoryResponse findByVariantId(
            UUID variantId
    ) {

        Inventory inventory =
                inventoryRepository
                        .findByVariantId(variantId)
                        .orElseThrow(
                                () ->
                                        new InventoryNotFoundException(
                                                variantId
                                        )
                        );

        return toResponse(inventory);
    }

    @Transactional
    public AdminInventoryResponse adjust(
            UUID variantId,
            InventoryAdjustmentRequest request,
            String actorEmail,
            String requestId
    ) {

        int delta =
                validateDelta(
                        request.delta()
                );

        String reason =
                normalizeReason(
                        request.reason()
                );

        /*
         * Pessimistic write lock.
         *
         * Prevents concurrent stock adjustments
         * from modifying the same inventory row
         * simultaneously.
         */
        Inventory inventory =
                inventoryRepository
                        .findByVariantIdForUpdate(
                                variantId
                        )
                        .orElseThrow(
                                () ->
                                        new InventoryNotFoundException(
                                                variantId
                                        )
                        );

        int quantityBefore =
                inventory.getQuantityOnHand();

        int quantityReserved =
                inventory.getQuantityReserved();

        int quantityAfter;

        try {

            quantityAfter =
                    Math.addExact(
                            quantityBefore,
                            delta
                    );

        } catch (ArithmeticException exception) {

            throw new InvalidInventoryAdjustmentException(
                    "Inventory adjustment exceeds the supported quantity range."
            );
        }

        /*
         * Reserved stock belongs to existing
         * pending orders and cannot disappear
         * through a manual admin adjustment.
         */
        if (quantityAfter < quantityReserved) {

            throw new InventoryAdjustmentConflictException(
                    "Adjustment would reduce physical stock below the reserved quantity."
            );
        }

        inventory.setQuantityOnHand(
                quantityAfter
        );

        /*
         * Flush so @PreUpdate updates updatedAt
         * before we build the API response.
         */
        Inventory saved =
                inventoryRepository
                        .saveAndFlush(
                                inventory
                        );

        String auditDetails =
                buildAuditDetails(
                        saved,
                        quantityBefore,
                        quantityAfter,
                        delta,
                        reason
                );

        auditService.record(
                actorEmail,
                AUDIT_ACTION,
                AUDIT_RESOURCE,
                saved.getId().toString(),
                auditDetails,
                requestId
        );

        return toResponse(saved);
    }

    private int validateDelta(
            Integer delta
    ) {

        if (delta == null) {

            throw new InvalidInventoryAdjustmentException(
                    "Inventory adjustment quantity is required."
            );
        }

        if (delta == 0) {

            throw new InvalidInventoryAdjustmentException(
                    "Inventory adjustment cannot be zero."
            );
        }

        return delta;
    }

    private String normalizeReason(
            String reason
    ) {

        if (reason == null
                || reason.isBlank()) {

            throw new InvalidInventoryAdjustmentException(
                    "Inventory adjustment reason is required."
            );
        }

        return reason
                .trim()
                .replace('\n', ' ')
                .replace('\r', ' ');
    }

    private String buildAuditDetails(
            Inventory inventory,
            int quantityBefore,
            int quantityAfter,
            int delta,
            String reason
    ) {

        return "variantId="
                + inventory.getVariant().getId()
                + "; sku="
                + inventory.getVariant().getSku()
                + "; delta="
                + delta
                + "; onHandBefore="
                + quantityBefore
                + "; onHandAfter="
                + quantityAfter
                + "; reserved="
                + inventory.getQuantityReserved()
                + "; reason="
                + reason;
    }

    private AdminInventoryResponse toResponse(
            Inventory inventory
    ) {

        return new AdminInventoryResponse(
                inventory.getId(),
                inventory.getVariant().getId(),
                inventory.getVariant().getSku(),
                inventory.getQuantityOnHand(),
                inventory.getQuantityReserved(),
                inventory.getAvailableQuantity(),
                inventory.getReorderLevel(),
                inventory.isLowStock(),
                inventory.getVersion(),
                inventory.getUpdatedAt()
        );
    }
}