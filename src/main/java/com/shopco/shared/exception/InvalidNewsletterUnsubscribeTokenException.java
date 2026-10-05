package com.shopco.shared.exception;

public class InvalidNewsletterUnsubscribeTokenException
        extends RuntimeException {

    public InvalidNewsletterUnsubscribeTokenException() {

        super(
                "The newsletter unsubscribe link is invalid."
        );
    }
}