package com.shopco.shared.exception;

public class PaymentEventConflictException
        extends RuntimeException {

    public PaymentEventConflictException() {
        super(
                "The payment event has already been associated with another order."
        );
    }
}