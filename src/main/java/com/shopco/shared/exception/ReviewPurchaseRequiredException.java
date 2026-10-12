package com.shopco.shared.exception;

public class ReviewPurchaseRequiredException
        extends RuntimeException {

    public ReviewPurchaseRequiredException() {

        super(
                "Only customers who purchased this product can review it."
        );
    }
}