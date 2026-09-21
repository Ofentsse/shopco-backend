package com.shopco.shared.exception;

public class ProductNotFoundException extends RuntimeException {

    public ProductNotFoundException(String slug) {
        super(
                "Product with slug '" +
                slug +
                "' was not found."
        );
    }
}