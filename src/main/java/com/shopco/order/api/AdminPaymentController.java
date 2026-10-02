package com.shopco.order.api;

import com.shopco.order.application.PaymentLifecycleService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@Profile("local")
@RestController
@RequestMapping("/api/v1/admin/orders")
public class AdminPaymentController {

    private final PaymentLifecycleService paymentLifecycleService;

    public AdminPaymentController(
            PaymentLifecycleService paymentLifecycleService
    ) {
        this.paymentLifecycleService = paymentLifecycleService;
    }

    @PostMapping("/{orderNumber}/payment/success")
    public OrderStatusResponse paymentSuccess(
            @PathVariable
            String orderNumber,

            @Valid
            @RequestBody
            PaymentSuccessRequest request
    ) {
        return paymentLifecycleService.paymentSucceeded(
                orderNumber,
                request
        );
    }

    @PostMapping("/{orderNumber}/payment/failure")
    public OrderStatusResponse paymentFailure(
            @PathVariable
            String orderNumber,

            @Valid
            @RequestBody
            PaymentFailureRequest request
    ) {
        return paymentLifecycleService.paymentFailed(
                orderNumber,
                request
        );
    }
}