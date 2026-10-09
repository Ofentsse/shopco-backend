package com.shopco.cart.api;

import com.shopco.cart.application.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cart")
public class CartController {

    private final CartService
            cartService;

    public CartController(
            CartService cartService
    ) {

        this.cartService =
                cartService;
    }

    @GetMapping
    public CartResponse getCart(
            Authentication authentication
    ) {

        return cartService.getCart(
                authentication.getName()
        );
    }

    @PostMapping("/items")
    public CartResponse addItem(
            Authentication authentication,

            @Valid
            @RequestBody
            AddCartItemRequest request
    ) {

        return cartService.addItem(
                authentication.getName(),
                request
        );
    }

    @PatchMapping("/items/{itemId}")
    public CartResponse updateItem(
            Authentication authentication,

            @PathVariable
            UUID itemId,

            @Valid
            @RequestBody
            UpdateCartItemRequest request
    ) {

        return cartService.updateItem(
                authentication.getName(),
                itemId,
                request
        );
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(
            Authentication authentication,

            @PathVariable
            UUID itemId
    ) {

        return cartService.removeItem(
                authentication.getName(),
                itemId
        );
    }

    @DeleteMapping
    public ResponseEntity<Void> clearCart(
            Authentication authentication
    ) {

        cartService.clearCart(
                authentication.getName()
        );

        return ResponseEntity
                .noContent()
                .build();
    }
}