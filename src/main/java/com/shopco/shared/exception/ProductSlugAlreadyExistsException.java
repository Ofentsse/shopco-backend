package com.shopco.shared.exception;

public class ProductSlugAlreadyExistsException
        extends RuntimeException {

    public ProductSlugAlreadyExistsException(
            String slug
    ) {
        super(
                "A product with slug '" +
                slug +
                "' already exists."
        );
    }
}