package com.shopco.shared.exception;

public class ProductSkuAlreadyExistsException
        extends RuntimeException {

    public ProductSkuAlreadyExistsException(
            String sku
    ) {
        super(
                "A product variant with SKU '" +
                sku +
                "' already exists."
        );
    }
}