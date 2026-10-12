package com.shopco.catalog.api.admin;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductImageRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_IMAGE_URL_MAX
        )
        String imageUrl,

        @Size(
                max =
                        ValidationLimits
                                .PRODUCT_IMAGE_ALT_TEXT_MAX
        )
        String altText,

        @Min(0)
        int sortOrder,

        boolean primaryImage

) {
}