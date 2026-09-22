package com.shopco.shared.exception;

import java.util.UUID;

public class ProductVariantNotFoundException
        extends RuntimeException {

    public ProductVariantNotFoundException(
            UUID variantId
    ) {
        super(
                "Product variant '" +
                variantId +
                "' was not found."
        );
    }
}