package com.shopco.shared.exception;

public class InvalidRefreshTokenException
        extends RuntimeException {

    public InvalidRefreshTokenException() {
        super(
                "The session is invalid or has expired."
        );
    }
}