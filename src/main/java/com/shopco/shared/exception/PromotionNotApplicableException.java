package com.shopco.shared.exception;

public class PromotionNotApplicableException
        extends RuntimeException {

    public PromotionNotApplicableException(
            String message
    ) {
        super(message);
    }
}