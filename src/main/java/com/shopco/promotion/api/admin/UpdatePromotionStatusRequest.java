package com.shopco.promotion.api.admin;

import jakarta.validation.constraints.NotNull;

public record UpdatePromotionStatusRequest(

        @NotNull
        Boolean active
) {
}