package com.shopco.review.api.admin;

import com.shopco.review.domain.ReviewStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateReviewStatusRequest(

        @NotNull
        ReviewStatus status

) {
}