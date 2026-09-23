package com.shopco.shared.exception;

public class InvalidIdempotencyKeyException
        extends RuntimeException {

    public InvalidIdempotencyKeyException() {
        super(
                "A valid Idempotency-Key header is required."
        );
    }
}