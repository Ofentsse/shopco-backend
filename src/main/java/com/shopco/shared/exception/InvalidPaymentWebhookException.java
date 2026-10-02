package com.shopco.shared.exception;

public class InvalidPaymentWebhookException
        extends RuntimeException {

    public InvalidPaymentWebhookException() {
        super(
                "The payment webhook signature is invalid."
        );
    }
}