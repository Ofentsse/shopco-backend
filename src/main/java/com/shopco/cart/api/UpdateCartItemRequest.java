package com.shopco.cart.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record UpdateCartItemRequest(

        @NotNull
        @Min(1)
        @Max(
                ValidationLimits
                        .CART_QUANTITY_MAX
        )
        Integer quantity

) {
}