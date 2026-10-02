package com.shopco.payment.application;

import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.order.repository.OrderRepository;
import com.shopco.payment.api.PayFastInitializationResponse;
import com.shopco.payment.payfast.PayFastProperties;
import com.shopco.payment.payfast.PayFastSignatureService;
import com.shopco.shared.exception.InvalidOrderStateException;
import com.shopco.shared.exception.OrderNotFoundException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class PayFastPaymentService {

    private static final String PROVIDER = "payfast";

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;
    private final PayFastProperties payFastProperties;
    private final PayFastSignatureService signatureService;

    public PayFastPaymentService(
            UserRepository userRepository,
            OrderRepository orderRepository,
            PayFastProperties payFastProperties,
            PayFastSignatureService signatureService
    ) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
        this.payFastProperties = payFastProperties;
        this.signatureService = signatureService;
    }

    @Transactional(readOnly = true)
    public PayFastInitializationResponse initialize(
            String email,
            String orderNumber
    ) {

        /*
         * Ensure PayFast configuration is complete
         * before attempting payment initialization.
         */
        payFastProperties.validateConfiguration();

        User user = userRepository
                .findByEmailIgnoreCase(email)
                .orElseThrow(
                        () -> new IllegalStateException(
                                "Authenticated user no longer exists."
                        )
                );

        Order order = orderRepository
                .findByOrderNumberAndUserId(
                        orderNumber,
                        user.getId()
                )
                .orElseThrow(
                        () -> new OrderNotFoundException(
                                orderNumber
                        )
                );

        /*
         * Payments may only be initialized for
         * orders that are waiting for payment.
         */
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidOrderStateException(
                    "Payment can only be initialized for a pending-payment order."
            );
        }

        /*
         * LinkedHashMap is intentional.
         *
         * PayFast signature generation depends on
         * the documented PayFast field order.
         *
         * Do not replace this with a TreeMap and
         * do not alphabetically sort the fields.
         */
        Map<String, String> fields =
                buildPaymentFields(
                        user,
                        order
                );

        /*
         * Generate the signature BEFORE adding
         * the signature field itself.
         */
        String signature =
                signatureService.generate(
                        fields,
                        payFastProperties.getPassphrase()
                );

        /*
         * Signature must be the final field added.
         */
        fields.put(
                "signature",
                signature
        );

        /*
         * Return exactly the fields that were signed.
         *
         * The frontend / test HTML must submit
         * every field contained in this map,
         * without changing any values.
         */
        Map<String, String> responseFields =
                Collections.unmodifiableMap(
                        new LinkedHashMap<>(fields)
                );

        return new PayFastInitializationResponse(
                PROVIDER,
                payFastProperties.getProcessUrl(),
                responseFields
        );
    }

    /**
     * Builds the PayFast payment fields in the expected
     * custom-integration field order.
     *
     * The same resulting fields must later be submitted
     * to PayFast exactly as returned.
     */
    private Map<String, String> buildPaymentFields(
            User user,
            Order order
    ) {

        Map<String, String> fields =
                new LinkedHashMap<>();

        /*
         * ------------------------------------------------
         * 1. Merchant details
         * ------------------------------------------------
         */

        fields.put(
                "merchant_id",
                payFastProperties.getMerchantId()
        );

        fields.put(
                "merchant_key",
                payFastProperties.getMerchantKey()
        );

        fields.put(
                "return_url",
                payFastProperties.getReturnUrl()
        );

        fields.put(
                "cancel_url",
                payFastProperties.getCancelUrl()
        );

        fields.put(
                "notify_url",
                payFastProperties.getNotifyUrl()
        );

        /*
         * ------------------------------------------------
         * 2. Customer details
         * ------------------------------------------------
         */

        putIfNotBlank(
                fields,
                "name_first",
                order.getDeliveryFirstName()
        );

        putIfNotBlank(
                fields,
                "name_last",
                order.getDeliveryLastName()
        );

        putIfNotBlank(
                fields,
                "email_address",
                user.getEmail()
        );

        /*
         * ------------------------------------------------
         * 3. Transaction details
         * ------------------------------------------------
         */

        fields.put(
                "m_payment_id",
                order.getOrderNumber()
        );

        fields.put(
                "amount",
                formatAmount(order)
        );

        fields.put(
                "item_name",
                buildItemName(order)
        );

        fields.put(
                "item_description",
                buildItemDescription(order)
        );

        return fields;
    }

    /**
     * Adds optional PayFast fields only when they
     * contain an actual value.
     *
     * This prevents blank fields from being included
     * in the submitted payment data.
     */
    private void putIfNotBlank(
            Map<String, String> fields,
            String key,
            String value
    ) {

        if (value == null) {
            return;
        }

        String trimmedValue = value.trim();

        if (trimmedValue.isBlank()) {
            return;
        }

        fields.put(
                key,
                trimmedValue
        );
    }

    /**
     * PayFast expects the amount formatted with
     * exactly two decimal places.
     *
     * Example:
     *
     * 1299.00
     */
    private String formatAmount(
            Order order
    ) {

        return order
                .getTotalAmount()
                .setScale(
                        2,
                        RoundingMode.UNNECESSARY
                )
                .toPlainString();
    }

    /**
     * Maximum length kept at 100 characters.
     */
    private String buildItemName(
            Order order
    ) {

        String value =
                "SHOP.CO Order "
                        + order.getOrderNumber();

        return truncate(
                value,
                100
        );
    }

    /**
     * Longer human-readable payment description.
     */
    private String buildItemDescription(
            Order order
    ) {

        String value =
                "Payment for SHOP.CO order "
                        + order.getOrderNumber();

        return truncate(
                value,
                255
        );
    }

    private String truncate(
            String value,
            int maxLength
    ) {

        if (value == null) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(
                0,
                maxLength
        );
    }
}