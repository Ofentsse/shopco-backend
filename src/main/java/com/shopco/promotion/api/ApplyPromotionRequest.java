package com.shopco.promotion.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApplyPromotionRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PROMOTION_CODE_MAX
        )
        String code

) {
}