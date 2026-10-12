package com.shopco.review.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record UpdateReviewRequest(

        @Min(1)
        @Max(5)
        int rating,

        @Size(
                max =
                        ValidationLimits
                                .REVIEW_TITLE_MAX
        )
        String title,

        @Size(
                max =
                        ValidationLimits
                                .REVIEW_BODY_MAX
        )
        String body

) {
}