package com.shopco.inventory.application;

import com.shopco.catalog.domain.ProductVariant;
import com.shopco.catalog.repository.ProductVariantRepository;
import com.shopco.inventory.api.InventoryResponse;
import com.shopco.inventory.api.SetStockRequest;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.shared.exception.ProductVariantNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductVariantRepository productVariantRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductVariantRepository productVariantRepository) {
        this.inventoryRepository = inventoryRepository;

        this.productVariantRepository = productVariantRepository;
    }

    @Transactional
    public InventoryResponse setStock(
            UUID variantId,
            SetStockRequest request) {

        ProductVariant variant = productVariantRepository
                .findById(variantId)
                .orElseThrow(
                        () -> new ProductVariantNotFoundException(
                                variantId));

        Inventory inventory = inventoryRepository
                .findByVariantId(variantId)
                .orElseGet(
                        () -> new Inventory(
                                variant,
                                0,
                                0));

        inventory.setQuantityOnHand(
                request.quantityOnHand());

        inventory.setReorderLevel(
                request.reorderLevel());

        Inventory saved = inventoryRepository.save(
                inventory);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public InventoryResponse getInventory(
            UUID variantId) {

        Inventory inventory = inventoryRepository
                .findByVariantId(variantId)
                .orElseThrow(
                        () -> new ProductVariantNotFoundException(
                                variantId));

        return toResponse(inventory);
    }

    private InventoryResponse toResponse(
            Inventory inventory) {

        return new InventoryResponse(
                inventory.getVariant().getId(),
                inventory.getVariant().getSku(),
                inventory.getQuantityOnHand(),
                inventory.getQuantityReserved(),
                inventory.getAvailableQuantity(),
                inventory.getReorderLevel(),
                inventory.isLowStock(),
                inventory.getUpdatedAt());
    }
}