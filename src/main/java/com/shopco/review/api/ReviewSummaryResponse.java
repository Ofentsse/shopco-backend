package com.shopco.review.api;

import java.math.BigDecimal;
import java.util.UUID;

public record ReviewSummaryResponse(

        UUID productId,

        BigDecimal averageRating,

        long reviewCount

) {
}