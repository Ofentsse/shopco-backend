package com.shopco.shared.exception;

public class InsufficientStockException
        extends RuntimeException {

    public InsufficientStockException(
            String sku,
            int requested,
            int available
    ) {
        super(
                "Insufficient stock for SKU '" +
                sku +
                "'. Requested: " +
                requested +
                ", available: " +
                available +
                "."
        );
    }
}