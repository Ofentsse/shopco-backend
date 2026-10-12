package com.shopco.order.api;

import com.shopco.order.application.CheckoutService;
import com.shopco.shared.exception.InvalidIdempotencyKeyException;
import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/checkout")
public class CheckoutController {

    private final CheckoutService
            checkoutService;

    public CheckoutController(
            CheckoutService checkoutService
    ) {

        this.checkoutService =
                checkoutService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> checkout(

            Authentication authentication,

            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,

            @Valid
            @RequestBody
            CheckoutRequest request
    ) {

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length()
                > ValidationLimits
                        .IDEMPOTENCY_KEY_MAX) {

            throw new InvalidIdempotencyKeyException();
        }

        OrderResponse response =
                checkoutService.checkout(
                        authentication.getName(),
                        idempotencyKey.trim(),
                        request
                );

        return ResponseEntity
                .status(
                        HttpStatus.CREATED
                )
                .body(
                        response
                );
    }
}