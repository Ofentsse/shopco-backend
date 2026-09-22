package com.shopco.inventory.api;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record SetStockRequest(

        @NotNull
        @Min(0)
        Integer quantityOnHand,

        @NotNull
        @Min(0)
        Integer reorderLevel

) {
}