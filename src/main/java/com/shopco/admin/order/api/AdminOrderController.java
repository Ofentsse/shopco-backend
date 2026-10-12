package com.shopco.admin.order.api;

import com.shopco.admin.order.application.AdminOrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/orders")
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final AdminOrderService
            orderService;

    public AdminOrderController(
            AdminOrderService orderService
    ) {

        this.orderService =
                orderService;
    }

    @GetMapping
    public Page<AdminOrderResponse> findAll(
            @RequestParam(required = false)
            String status,
            Pageable pageable
    ) {

        return orderService.findAll(
                status,
                pageable
        );
    }

    @GetMapping("/{orderNumber}")
    public AdminOrderResponse findByOrderNumber(
            @PathVariable
            String orderNumber
    ) {

        return orderService
                .findByOrderNumber(
                        orderNumber
                );
    }

    @PostMapping("/{orderNumber}/cancel")
    public AdminOrderResponse cancel(
            @PathVariable
            String orderNumber,

            @Valid
            @RequestBody
            AdminOrderCancellationRequest request,

            Authentication authentication,

            @RequestHeader(
                    value = "X-Request-ID",
                    required = false
            )
            String requestId
    ) {

        return orderService.cancel(
                orderNumber,
                request.reason(),
                authentication.getName(),
                requestId
        );
    }
}