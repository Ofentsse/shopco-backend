package com.shopco.promotion.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PromotionCodeRequest(

        @NotBlank
        @Size(max = 64)
        String code
) {
}