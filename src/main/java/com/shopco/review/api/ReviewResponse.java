package com.shopco.review.api;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(

        UUID id,

        UUID productId,

        String firstName,

        int rating,

        String title,

        String body,

        boolean verifiedPurchase,

        Instant createdAt,

        Instant updatedAt

) {
}