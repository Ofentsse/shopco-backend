package com.shopco.shared.exception;

public class OrderNotFoundException
        extends RuntimeException {

    public OrderNotFoundException(
            String orderNumber
    ) {
        super(
                "Order '" +
                orderNumber +
                "' was not found."
        );
    }
}