package com.shopco.catalog.api.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProductImageRequest(

        @NotBlank
        @Size(max = 1000)
        String imageUrl,

        @Size(max = 255)
        String altText,

        @Min(0)
        int sortOrder,

        boolean primaryImage

) {
}