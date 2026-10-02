package com.shopco.shared.exception;

import java.util.UUID;

public class PromotionNotFoundException
        extends RuntimeException {

    public PromotionNotFoundException(
            UUID id
    ) {

        super(
                "Promotion '"
                        + id
                        + "' was not found."
        );
    }

    public PromotionNotFoundException(
            String code
    ) {

        super(
                "Promotion with code '"
                        + code
                        + "' was not found."
        );
    }
}