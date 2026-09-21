package com.shopco.catalog.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductVariantResponse(

        UUID id,
        String sku,
        String colour,
        String size,

        BigDecimal price,
        BigDecimal effectivePrice

) {
}