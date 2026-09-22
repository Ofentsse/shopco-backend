package com.shopco.inventory.api;

import java.time.Instant;
import java.util.UUID;

public record InventoryResponse(

        UUID variantId,
        String sku,

        int quantityOnHand,
        int quantityReserved,
        int availableQuantity,

        int reorderLevel,
        boolean lowStock,

        Instant updatedAt

) {
}