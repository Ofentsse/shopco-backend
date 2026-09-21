package com.shopco.catalog.api;

import java.util.UUID;

public record ProductCategoryResponse(

        UUID id,
        String name,
        String slug

) {
}