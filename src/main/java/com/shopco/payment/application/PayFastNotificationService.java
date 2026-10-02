package com.shopco.payment.application;

import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.application.PaymentLifecycleService;
import com.shopco.order.domain.Order;
import com.shopco.order.repository.OrderRepository;
import com.shopco.payment.payfast.PayFastNotificationParser;
import com.shopco.payment.payfast.PayFastProperties;
import com.shopco.payment.payfast.PayFastSignatureService;
import com.shopco.payment.payfast.PayFastValidationClient;
import com.shopco.shared.exception.InvalidPayFastNotificationException;
import com.shopco.shared.exception.OrderNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Service
public class PayFastNotificationService {

    private static final String PROVIDER = "payfast";
    private static final String CURRENCY = "ZAR";

    private final PayFastNotificationParser parser;
    private final PayFastSignatureService signatureService;
    private final PayFastValidationClient validationClient;
    private final PayFastProperties properties;
    private final OrderRepository orderRepository;
    private final PaymentLifecycleService paymentLifecycleService;

    public PayFastNotificationService(
            PayFastNotificationParser parser,
            PayFastSignatureService signatureService,
            PayFastValidationClient validationClient,
            PayFastProperties properties,
            OrderRepository orderRepository,
            PaymentLifecycleService paymentLifecycleService
    ) {
        this.parser = parser;
        this.signatureService = signatureService;
        this.validationClient = validationClient;
        this.properties = properties;
        this.orderRepository = orderRepository;
        this.paymentLifecycleService = paymentLifecycleService;
    }

    @Transactional
    public void process(
            byte[] rawBody
    ) {

        properties.validateConfiguration();

        /*
         * STEP 1
         * Parse PayFast's application/x-www-form-urlencoded
         * notification body.
         */
        Map<String, String> fields =
                parser.parse(rawBody);

        /*
         * STEP 2
         * Check all critical PayFast fields exist.
         */
        validateRequiredFields(fields);

        /*
         * STEP 3
         * Verify that the merchant ID in the ITN
         * belongs to SHOP.CO.
         */
        validateMerchant(fields);

        /*
         * STEP 4
         * Verify the PayFast-generated signature.
         */
        validateSignature(fields);

        /*
         * STEP 5
         * Obtain a pessimistic database lock on
         * the order.
         *
         * Because process() is @Transactional,
         * this lock remains active until the
         * transaction completes.
         */
        Order order =
                findLockedOrder(fields);

        /*
         * STEP 6
         * Confirm the amount received from PayFast
         * matches SHOP.CO's authoritative order total.
         */
        validateAmount(
                fields,
                order
        );

        /*
         * STEP 7
         * Perform PayFast server-to-server validation.
         */
        validateWithPayFast(fields);

        /*
         * STEP 8
         * Apply the payment result.
         *
         * Only COMPLETE payments are allowed to
         * settle the order and inventory.
         */
        processPaymentStatus(
                fields,
                order
        );
    }

    private void validateRequiredFields(
            Map<String, String> fields
    ) {

        require(
                fields,
                "m_payment_id"
        );

        require(
                fields,
                "pf_payment_id"
        );

        require(
                fields,
                "payment_status"
        );

        require(
                fields,
                "merchant_id"
        );

        require(
                fields,
                "amount_gross"
        );

        require(
                fields,
                "signature"
        );
    }

    private void validateMerchant(
            Map<String, String> fields
    ) {

        String receivedMerchantId =
                fields.get(
                        "merchant_id"
                );

        if (!properties
                .getMerchantId()
                .equals(
                        receivedMerchantId
                )) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private void validateSignature(
            Map<String, String> fields
    ) {

        String receivedSignature =
                fields.get(
                        "signature"
                );

        boolean valid =
                signatureService.verify(
                        fields,
                        receivedSignature,
                        properties.getPassphrase()
                );

        if (!valid) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private Order findLockedOrder(
            Map<String, String> fields
    ) {

        String orderNumber =
                fields.get(
                        "m_payment_id"
                );

        return orderRepository
                .findByOrderNumberForUpdate(
                        orderNumber
                )
                .orElseThrow(
                        () ->
                                new OrderNotFoundException(
                                        orderNumber
                                )
                );
    }

    private void validateAmount(
            Map<String, String> fields,
            Order order
    ) {

        BigDecimal amountGross;

        try {

            amountGross =
                    new BigDecimal(
                            fields.get(
                                    "amount_gross"
                            )
                    );

        } catch (
                NumberFormatException exception
        ) {

            throw new InvalidPayFastNotificationException();
        }

        BigDecimal difference =
                amountGross
                        .subtract(
                                order.getTotalAmount()
                        )
                        .abs();

        /*
         * Reject the payment when the difference
         * exceeds one cent.
         */
        if (difference.compareTo(
                new BigDecimal("0.01")
        ) > 0) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private void validateWithPayFast(
            Map<String, String> fields
    ) {

        String validationString =
                signatureService
                        .createServerValidationString(
                                fields
                        );

        boolean valid =
                validationClient.validate(
                        validationString
                );

        if (!valid) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private void processPaymentStatus(
            Map<String, String> fields,
            Order order
    ) {

        String paymentStatus =
                fields.get(
                        "payment_status"
                );

        /*
         * Only PayFast COMPLETE payments
         * settle the SHOP.CO order.
         */
        if (!"COMPLETE".equalsIgnoreCase(
                paymentStatus
        )) {

            return;
        }

        BigDecimal amount =
                new BigDecimal(
                        fields.get(
                                "amount_gross"
                        )
                );

        String payFastPaymentId =
                fields.get(
                        "pf_payment_id"
                );

        /*
         * pf_payment_id becomes our external
         * payment event ID.
         *
         * PaymentLifecycleService already
         * provides idempotency through the
         * payment_events table.
         */
        paymentLifecycleService
                .paymentSucceeded(
                        order.getOrderNumber(),
                        new PaymentSuccessRequest(
                                PROVIDER,
                                payFastPaymentId,
                                amount,
                                CURRENCY
                        )
                );
    }

    private void require(
            Map<String, String> fields,
            String field
    ) {

        String value =
                fields.get(field);

        if (value == null
                || value.isBlank()) {

            throw new InvalidPayFastNotificationException();
        }
    }
}