package com.shopco.review.api.admin;

import com.shopco.review.domain.ReviewStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminReviewResponse(

        UUID id,

        UUID productId,

        String productName,

        UUID userId,

        String customerFirstName,

        String customerLastName,

        int rating,

        String title,

        String body,

        ReviewStatus status,

        boolean verifiedPurchase,

        Instant createdAt,

        Instant updatedAt

) {
}