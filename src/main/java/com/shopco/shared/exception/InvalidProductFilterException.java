package com.shopco.shared.exception;

public class InvalidProductFilterException
        extends RuntimeException {

    public InvalidProductFilterException(
            String message
    ) {
        super(message);
    }
}