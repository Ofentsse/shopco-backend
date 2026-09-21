package com.shopco.catalog.api.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreateProductResponse(

        UUID id,
        String name,
        String slug,
        BigDecimal basePrice,
        String currency,
        int variantCount,
        int imageCount,
        Instant createdAt

) {
}