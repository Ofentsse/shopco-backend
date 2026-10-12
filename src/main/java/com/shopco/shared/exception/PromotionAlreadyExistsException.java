package com.shopco.shared.exception;

public class PromotionAlreadyExistsException
        extends RuntimeException {

    public PromotionAlreadyExistsException(
            String code
    ) {

        super(
                "A promotion with code '"
                        + code
                        + "' already exists."
        );
    }
}