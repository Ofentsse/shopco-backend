package com.shopco.order.api;

import com.shopco.order.application.OrderCancellationService;
import com.shopco.order.application.OrderQueryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderQueryService orderQueryService;
    private final OrderCancellationService orderCancellationService;

    public OrderController(
            OrderQueryService orderQueryService,
            OrderCancellationService orderCancellationService
    ) {
        this.orderQueryService = orderQueryService;
        this.orderCancellationService = orderCancellationService;
    }

    @GetMapping
    public Page<OrderSummaryResponse> getOrders(
            Authentication authentication,

            @PageableDefault(size = 20)
            Pageable pageable
    ) {
        return orderQueryService.getOrders(
                authentication.getName(),
                pageable
        );
    }

    @GetMapping("/{orderNumber}")
    public OrderDetailResponse getOrder(
            Authentication authentication,

            @PathVariable
            String orderNumber
    ) {
        return orderQueryService.getOrder(
                authentication.getName(),
                orderNumber
        );
    }

    @PostMapping("/{orderNumber}/cancel")
    public OrderStatusResponse cancelOrder(
            Authentication authentication,

            @PathVariable
            String orderNumber
    ) {
        return orderCancellationService.cancel(
                authentication.getName(),
                orderNumber
        );
    }
}