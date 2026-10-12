package com.shopco.admin.inventory.api;

import java.time.Instant;
import java.util.UUID;

public record AdminInventoryResponse(

        UUID inventoryId,

        UUID variantId,

        String sku,

        int quantityOnHand,

        int quantityReserved,

        int availableQuantity,

        int reorderLevel,

        boolean lowStock,

        long version,

        Instant updatedAt

) {
}