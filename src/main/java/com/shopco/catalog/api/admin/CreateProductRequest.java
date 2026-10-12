package com.shopco.catalog.api.admin;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record CreateProductRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_NAME_MAX
        )
        String name,

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_SLUG_MAX
        )
        String slug,

        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_DESCRIPTION_MAX
        )
        String description,

        @NotNull
        @DecimalMin(
                value = "0.00",
                inclusive = true
        )
        @Digits(
                integer = 10,
                fraction = 2
        )
        BigDecimal basePrice,

        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_CATEGORY_IDS_MAX
        )
        Set<UUID> categoryIds,

        @Valid
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_VARIANTS_MAX
        )
        List<CreateVariantRequest> variants,

        @Valid
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_IMAGES_MAX
        )
        List<CreateProductImageRequest> images

) {
}