package com.shopco.shared.exception;

public class PaymentAmountMismatchException
        extends RuntimeException {

    public PaymentAmountMismatchException() {
        super(
                "Payment amount or currency does not match the order."
        );
    }
}