package com.shopco.payment.api;

import com.shopco.payment.application.PayFastNotificationService;
import com.shopco.payment.application.PayFastPaymentService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class PayFastPaymentController {

    private final PayFastPaymentService
            payFastPaymentService;

    private final PayFastNotificationService
            notificationService;

    public PayFastPaymentController(
            PayFastPaymentService payFastPaymentService,
            PayFastNotificationService notificationService
    ) {
        this.payFastPaymentService =
                payFastPaymentService;

        this.notificationService =
                notificationService;
    }

    @PostMapping(
            "/orders/{orderNumber}/payments/payfast/initialize"
    )
    public PayFastInitializationResponse initialize(

            Authentication authentication,

            @PathVariable
            String orderNumber
    ) {

        return payFastPaymentService.initialize(
                authentication.getName(),
                orderNumber
        );
    }

    @PostMapping(
            value = "/payments/payfast/notify",
            consumes =
                    MediaType.APPLICATION_FORM_URLENCODED_VALUE
    )
    public ResponseEntity<Void> notifyPayFast(
            @RequestBody
            byte[] rawBody
    ) {

        notificationService.process(
                rawBody
        );

        return ResponseEntity
                .ok()
                .build();
    }

    @GetMapping(
            "/payments/payfast/return"
    )
    public ResponseEntity<String> paymentReturn() {

        /*
         * Do NOT mark payment successful here.
         *
         * The ITN is authoritative.
         */
        return ResponseEntity.ok(
                "Payment submitted. The order status will be confirmed by PayFast."
        );
    }

    @GetMapping(
            "/payments/payfast/cancel"
    )
    public ResponseEntity<String> paymentCancel() {

        /*
         * Redirecting here does not itself
         * mutate the order.
         */
        return ResponseEntity.ok(
                "PayFast payment was cancelled."
        );
    }
}