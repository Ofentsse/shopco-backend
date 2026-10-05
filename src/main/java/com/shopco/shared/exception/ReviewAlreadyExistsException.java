package com.shopco.shared.exception;

public class ReviewAlreadyExistsException
        extends RuntimeException {

    public ReviewAlreadyExistsException() {

        super(
                "You have already reviewed this product."
        );
    }
}