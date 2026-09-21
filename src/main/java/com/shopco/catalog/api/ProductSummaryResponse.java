package com.shopco.catalog.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductSummaryResponse(

        UUID id,
        String name,
        String slug,
        BigDecimal price,
        String currency,
        String primaryImageUrl

) {
}