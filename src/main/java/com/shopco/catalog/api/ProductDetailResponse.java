package com.shopco.catalog.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record ProductDetailResponse(

        UUID id,
        String name,
        String slug,
        String description,

        BigDecimal basePrice,
        String currency,

        List<ProductCategoryResponse> categories,
        List<ProductVariantResponse> variants,
        List<ProductImageResponse> images

) {
}