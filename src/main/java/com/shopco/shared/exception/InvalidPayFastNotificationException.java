package com.shopco.shared.exception;

public class InvalidPayFastNotificationException
        extends RuntimeException {

    public InvalidPayFastNotificationException() {
        super(
                "The PayFast payment notification is invalid."
        );
    }
}