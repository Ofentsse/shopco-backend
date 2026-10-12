package com.shopco.shared.exception;

public class PaymentReferenceNotFoundException
        extends RuntimeException {

    public PaymentReferenceNotFoundException(
            String reference
    ) {
        super(
                "Payment reference '" +
                reference +
                "' was not found."
        );
    }
}