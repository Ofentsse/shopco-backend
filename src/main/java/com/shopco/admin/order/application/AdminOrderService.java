package com.shopco.admin.order.application;

import com.shopco.admin.audit.application.AdminAuditService;
import com.shopco.admin.order.api.AdminOrderItemResponse;
import com.shopco.admin.order.api.AdminOrderResponse;
import com.shopco.admin.order.repository.AdminOrderRepository;
import com.shopco.inventory.domain.Inventory;
import com.shopco.inventory.repository.InventoryRepository;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.promotion.domain.PromotionRedemption;
import com.shopco.promotion.repository.PromotionRedemptionRepository;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.InventoryNotFoundException;
import com.shopco.shared.exception.OrderNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class AdminOrderService {

    private static final String AUDIT_ACTION =
            "ADMIN_ORDER_CANCELLED";

    private static final String AUDIT_RESOURCE =
            "ORDER";

    private final AdminOrderRepository
            adminOrderRepository;

    private final OrderRepository
            orderRepository;

    private final InventoryRepository
            inventoryRepository;

    private final PromotionRedemptionRepository
            promotionRedemptionRepository;

    private final AdminAuditService
            auditService;

    public AdminOrderService(
            AdminOrderRepository adminOrderRepository,
            OrderRepository orderRepository,
            InventoryRepository inventoryRepository,
            PromotionRedemptionRepository promotionRedemptionRepository,
            AdminAuditService auditService
    ) {

        this.adminOrderRepository =
                adminOrderRepository;

        this.orderRepository =
                orderRepository;

        this.inventoryRepository =
                inventoryRepository;

        this.promotionRedemptionRepository =
                promotionRedemptionRepository;

        this.auditService =
                auditService;
    }

    @Transactional(readOnly = true)
    public Page<AdminOrderResponse> findAll(
            String status,
            Pageable pageable
    ) {

        String normalizedStatus =
                normalizeStatus(status);

        return adminOrderRepository
                .findAllForAdmin(
                        normalizedStatus,
                        pageable
                )
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public AdminOrderResponse findByOrderNumber(
            String orderNumber
    ) {

        String normalizedOrderNumber =
                normalizeOrderNumber(
                        orderNumber
                );

        Order order =
                adminOrderRepository
                        .findByOrderNumber(
                                normalizedOrderNumber
                        )
                        .orElseThrow(
                                () ->
                                        new OrderNotFoundException(
                                                normalizedOrderNumber
                                        )
                        );

        return toResponse(order);
    }

    @Transactional
    public AdminOrderResponse cancel(
            String orderNumber,
            String reason,
            String actorEmail,
            String requestId
    ) {

        String normalizedOrderNumber =
                normalizeOrderNumber(
                        orderNumber
                );

        String normalizedReason =
                normalizeReason(
                        reason
                );

        /*
         * Lock the order first.
         *
         * This prevents two cancellation requests
         * from releasing the same stock twice.
         */
        Order order =
                orderRepository
                        .findByOrderNumberForUpdate(
                                normalizedOrderNumber
                        )
                        .orElseThrow(
                                () ->
                                        new OrderNotFoundException(
                                                normalizedOrderNumber
                                        )
                        );

        /*
         * Idempotency protection.
         *
         * A repeated admin cancellation request
         * must not release inventory twice.
         */
        if (order.getStatus()
                == OrderStatus.CANCELLED) {

            return toResponse(order);
        }

        /*
         * Paid, failed, or otherwise terminal orders
         * cannot use this normal cancellation flow.
         */
        if (order.getStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Only pending-payment orders can be cancelled."
            );
        }

        /*
         * Aggregate quantities by variant.
         *
         * This is safer even if an order somehow
         * contains more than one line for the same
         * product variant.
         */
        Map<UUID, Integer> quantitiesByVariant =
                new TreeMap<>(
                        Comparator.comparing(
                                UUID::toString
                        )
                );

        order.getItems()
                .forEach(item -> {

                    UUID variantId =
                            item.getVariant()
                                    .getId();

                    quantitiesByVariant.merge(
                            variantId,
                            item.getQuantity(),
                            Integer::sum
                    );
                });

        int releasedQuantity =
                0;

        /*
         * Lock inventory rows in deterministic
         * variant-ID order.
         *
         * This follows the same deadlock-reduction
         * strategy used during checkout.
         */
        for (Map.Entry<UUID, Integer> entry
                : quantitiesByVariant.entrySet()) {

            UUID variantId =
                    entry.getKey();

            int quantity =
                    entry.getValue();

            Inventory inventory =
                    inventoryRepository
                            .findByVariantIdForUpdate(
                                    variantId
                            )
                            .orElseThrow(
                                    () ->
                                            new InventoryNotFoundException(
                                                    variantId
                                            )
                            );

            /*
             * Release the reservation only.
             *
             * quantityOnHand does NOT increase
             * because checkout never removed
             * physical stock — it only reserved it.
             */
            inventory.release(
                    quantity
            );

            releasedQuantity +=
                    quantity;
        }

        /*
         * Release promotion reservation when
         * this order used a promotion.
         *
         * No redemption row simply means that
         * this order had no promotion reservation.
         */
        PromotionRedemption redemption =
                promotionRedemptionRepository
                        .findByOrderIdForUpdate(
                                order.getId()
                        )
                        .orElse(null);

        boolean promotionReleased =
                false;

        if (redemption != null) {

            redemption.release();

            promotionReleased =
                    true;
        }

        /*
         * Domain transition:
         *
         * PENDING_PAYMENT -> CANCELLED
         */
        order.cancel();

        /*
         * Changes to inventory, promotion redemption,
         * order state and audit record all participate
         * in the same transaction.
         */
        String auditDetails =
                buildCancellationAuditDetails(
                        order,
                        releasedQuantity,
                        promotionReleased,
                        normalizedReason
                );

        auditService.record(
                actorEmail,
                AUDIT_ACTION,
                AUDIT_RESOURCE,
                order.getId().toString(),
                auditDetails,
                requestId
        );

        return toResponse(order);
    }

    private String buildCancellationAuditDetails(
            Order order,
            int releasedQuantity,
            boolean promotionReleased,
            String reason
    ) {

        return "orderNumber="
                + order.getOrderNumber()
                + "; releasedInventoryQuantity="
                + releasedQuantity
                + "; promotionCode="
                + valueOrNone(
                        order.getPromotionCode()
                )
                + "; promotionReleased="
                + promotionReleased
                + "; reason="
                + reason;
    }

    private String valueOrNone(
            String value
    ) {

        if (value == null
                || value.isBlank()) {

            return "NONE";
        }

        return value;
    }

    private String normalizeStatus(
            String status
    ) {

        if (status == null
                || status.isBlank()) {

            return null;
        }

        return status
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }

    private String normalizeOrderNumber(
            String orderNumber
    ) {

        if (orderNumber == null
                || orderNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Order number is required."
            );
        }

        return orderNumber.trim();
    }

    private String normalizeReason(
            String reason
    ) {

        if (reason == null
                || reason.isBlank()) {

            throw new IllegalArgumentException(
                    "Cancellation reason is required."
            );
        }

        return reason
                .trim()
                .replace('\n', ' ')
                .replace('\r', ' ');
    }

    private AdminOrderResponse toResponse(
            Order order
    ) {

        var items =
                order.getItems()
                        .stream()
                        .map(item ->
                                new AdminOrderItemResponse(
                                        item.getProductName(),
                                        item.getSku(),
                                        item.getColour(),
                                        item.getSize(),
                                        item.getQuantity(),
                                        item.getUnitPrice(),
                                        item.getLineTotal()
                                )
                        )
                        .toList();

        return new AdminOrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().toString(),
                items,
                order.getSubtotal(),
                order.getShippingFee(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getCreatedAt()
        );
    }
}