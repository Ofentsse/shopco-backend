package com.shopco.catalog.api.admin;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateVariantRequest(

        @NotBlank
        @Size(max = 100)
        String sku,

        @Size(max = 80)
        String colour,

        @Size(max = 50)
        String size,

        @DecimalMin(value = "0.00")
        @Digits(integer = 10, fraction = 2)
        BigDecimal price

) {
}