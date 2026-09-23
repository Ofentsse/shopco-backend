package com.shopco.shared.exception;

public class EmptyCartException
        extends RuntimeException {

    public EmptyCartException() {
        super(
                "The cart is empty and cannot be checked out."
        );
    }
}