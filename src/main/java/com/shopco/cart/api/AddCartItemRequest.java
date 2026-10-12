package com.shopco.cart.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddCartItemRequest(

        @NotNull
        UUID variantId,

        @NotNull
        @Min(1)
        @Max(
                ValidationLimits
                        .CART_QUANTITY_MAX
        )
        Integer quantity

) {
}