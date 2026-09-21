package com.shopco.catalog.api;

import java.util.UUID;

public record ProductImageResponse(

        UUID id,
        String imageUrl,
        String altText,
        int sortOrder,
        boolean primaryImage

) {
}