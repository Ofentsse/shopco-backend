package com.shopco.catalog.api.admin;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateVariantRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_SKU_MAX
        )
        String sku,

        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_COLOUR_MAX
        )
        String colour,

        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_SIZE_MAX
        )
        String size,

        @DecimalMin(
                value = "0.00",
                inclusive = true
        )
        @Digits(
                integer = 10,
                fraction = 2
        )
        BigDecimal price

) {
}