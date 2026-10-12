package com.shopco.shared.exception;

import java.util.UUID;

public class InventoryNotFoundException
        extends RuntimeException {

    public InventoryNotFoundException(
            UUID variantId
    ) {

        super(
                "Inventory does not exist for variant "
                        + variantId
                        + "."
        );
    }
}