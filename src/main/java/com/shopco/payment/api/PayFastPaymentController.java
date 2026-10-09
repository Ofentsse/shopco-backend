package com.shopco.payment.api;

import com.shopco.payment.application.PayFastNotificationService;
import com.shopco.payment.application.PayFastPaymentService;
import com.shopco.shared.validation.ValidationLimits;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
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
            @NotBlank
            @Size(
                    max =
                            ValidationLimits
                                    .ORDER_NUMBER_MAX
            )
            String orderNumber
    ) {

        return payFastPaymentService.initialize(
                authentication.getName(),
                orderNumber.trim()
        );
    }

    @PostMapping(
            value =
                    "/payments/payfast/notify",
            consumes =
                    MediaType
                            .APPLICATION_FORM_URLENCODED_VALUE
    )
    public ResponseEntity<Void> notifyPayFast(

            HttpServletRequest request,

            @RequestBody
            byte[] rawBody
    ) {

        notificationService.process(
                rawBody,
                request.getRemoteAddr()
        );

        return ResponseEntity
                .ok()
                .build();
    }

    @GetMapping(
            "/payments/payfast/return"
    )
    public ResponseEntity<String> paymentReturn() {

        return ResponseEntity.ok(
                "Payment submitted. The order status will be confirmed by PayFast."
        );
    }

    @GetMapping(
            "/payments/payfast/cancel"
    )
    public ResponseEntity<String> paymentCancel() {

        return ResponseEntity.ok(
                "PayFast payment was cancelled."
        );
    }
}