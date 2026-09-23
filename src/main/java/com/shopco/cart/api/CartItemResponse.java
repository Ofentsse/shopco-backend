package com.shopco.cart.api;

import java.math.BigDecimal;
import java.util.UUID;

public record CartItemResponse(

        UUID itemId,
        UUID variantId,

        String sku,

        String productName,
        String productSlug,

        String colour,
        String size,

        int quantity,

        BigDecimal unitPrice,
        BigDecimal lineTotal,

        int availableStock,

        String imageUrl

) {
}