package com.shopco.shared.exception;

public class ReviewNotFoundException
        extends RuntimeException {

    public ReviewNotFoundException() {

        super(
                "The requested review was not found."
        );
    }
}