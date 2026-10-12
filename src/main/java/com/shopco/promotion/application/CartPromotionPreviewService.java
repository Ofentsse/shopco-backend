package com.shopco.promotion.application;

import com.shopco.cart.api.CartResponse;
import com.shopco.cart.application.CartService;
import com.shopco.promotion.api.PromotionPreviewResponse;
import com.shopco.shared.exception.PromotionNotApplicableException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartPromotionPreviewService {

    private final CartService cartService;
    private final PromotionValidationService promotionValidationService;

    public CartPromotionPreviewService(
            CartService cartService,
            PromotionValidationService promotionValidationService
    ) {
        this.cartService = cartService;
        this.promotionValidationService =
                promotionValidationService;
    }

    @Transactional(readOnly = true)
    public PromotionPreviewResponse preview(
            String email,
            String promotionCode
    ) {

        /*
         * CartService loads the cart belonging to
         * the authenticated customer.
         */
        CartResponse cart =
                cartService.getCart(email);

        /*
         * A promotion cannot be previewed against
         * an empty cart.
         */
        if (cart.totalItems() <= 0) {

            throw new PromotionNotApplicableException(
                    "Promotion cannot be applied to an empty cart."
            );
        }

        /*
         * IMPORTANT:
         *
         * The subtotal comes from the backend cart.
         * The customer never provides their own subtotal.
         */
        return promotionValidationService.validate(
                promotionCode,
                cart.subtotal()
        );
    }
}