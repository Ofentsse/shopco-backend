package com.shopco.shared.exception;

import java.util.UUID;

public class CategoryNotFoundException
        extends RuntimeException {

    public CategoryNotFoundException(
            UUID categoryId
    ) {
        super(
                "Category '" +
                categoryId +
                "' was not found."
        );
    }
}