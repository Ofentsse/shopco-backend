package com.shopco.shared.exception;

public class InvalidInventoryAdjustmentException
        extends RuntimeException {

    public InvalidInventoryAdjustmentException(
            String message
    ) {

        super(message);
    }
}