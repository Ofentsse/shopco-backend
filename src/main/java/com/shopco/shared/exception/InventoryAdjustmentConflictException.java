package com.shopco.shared.exception;

public class InventoryAdjustmentConflictException
        extends RuntimeException {

    public InventoryAdjustmentConflictException(
            String message
    ) {

        super(message);
    }
}