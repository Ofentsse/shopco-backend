package com.shopco.order.api;

import com.shopco.order.application.OrderCancellationService;
import com.shopco.order.application.OrderQueryService;
import com.shopco.shared.validation.PageableValidator;
import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;

@RestController
@Validated
@RequestMapping("/api/v1/orders")
public class OrderController {

    private static final Set<String>
            ALLOWED_SORT_FIELDS =
            Set.of(
                    "createdAt",
                    "updatedAt",
                    "orderNumber",
                    "status",
                    "totalAmount"
            );

    private final OrderQueryService
            orderQueryService;

    private final OrderCancellationService
            orderCancellationService;

    public OrderController(
            OrderQueryService orderQueryService,
            OrderCancellationService orderCancellationService
    ) {

        this.orderQueryService =
                orderQueryService;

        this.orderCancellationService =
                orderCancellationService;
    }

    @GetMapping
    public Page<OrderSummaryResponse> getOrders(
            Authentication authentication,

            @PageableDefault(size = 20)
            Pageable pageable
    ) {

        PageableValidator.validate(
                pageable,
                ALLOWED_SORT_FIELDS
        );

        return orderQueryService.getOrders(
                authentication.getName(),
                pageable
        );
    }

    @GetMapping("/{orderNumber}")
    public OrderDetailResponse getOrder(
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

        return orderQueryService.getOrder(
                authentication.getName(),
                orderNumber.trim()
        );
    }

    @PostMapping("/{orderNumber}/cancel")
    public OrderStatusResponse cancelOrder(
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

        return orderCancellationService.cancel(
                authentication.getName(),
                orderNumber.trim()
        );
    }
}