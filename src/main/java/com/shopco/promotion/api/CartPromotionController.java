package com.shopco.promotion.api;

import com.shopco.promotion.application.CartPromotionPreviewService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
public class CartPromotionController {

    private final CartPromotionPreviewService
            cartPromotionPreviewService;

    public CartPromotionController(
            CartPromotionPreviewService cartPromotionPreviewService
    ) {
        this.cartPromotionPreviewService =
                cartPromotionPreviewService;
    }

    @PostMapping("/promotion-preview")
    public PromotionPreviewResponse preview(
            Authentication authentication,

            @Valid
            @RequestBody
            PromotionCodeRequest request
    ) {

        return cartPromotionPreviewService.preview(
                authentication.getName(),
                request.code()
        );
    }
}