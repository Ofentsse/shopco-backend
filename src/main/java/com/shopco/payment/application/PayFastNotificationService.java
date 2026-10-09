package com.shopco.payment.application;

import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.application.PaymentLifecycleService;
import com.shopco.payment.payfast.PayFastNotificationParser;
import com.shopco.payment.payfast.PayFastProperties;
import com.shopco.payment.payfast.PayFastSignatureService;
import com.shopco.payment.payfast.PayFastSourceIpValidator;
import com.shopco.payment.payfast.PayFastValidationClient;
import com.shopco.shared.exception.InvalidPayFastNotificationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

@Service
public class PayFastNotificationService {

    private static final String
            PROVIDER =
            "payfast";

    private static final String
            CURRENCY =
            "ZAR";

    private static final String
            STATUS_COMPLETE =
            "COMPLETE";

    private static final String
            STATUS_CANCELLED =
            "CANCELLED";

    private static final int
            MAX_NOTIFICATION_BODY_BYTES =
            64 * 1024;

    private final PayFastNotificationParser parser;

    private final PayFastSignatureService signatureService;

    private final PayFastValidationClient validationClient;

    private final PayFastSourceIpValidator sourceIpValidator;

    private final PayFastProperties properties;

    private final PaymentLifecycleService
            paymentLifecycleService;

    public PayFastNotificationService(
            PayFastNotificationParser parser,
            PayFastSignatureService signatureService,
            PayFastValidationClient validationClient,
            PayFastSourceIpValidator sourceIpValidator,
            PayFastProperties properties,
            PaymentLifecycleService paymentLifecycleService
    ) {

        this.parser =
                parser;

        this.signatureService =
                signatureService;

        this.validationClient =
                validationClient;

        this.sourceIpValidator =
                sourceIpValidator;

        this.properties =
                properties;

        this.paymentLifecycleService =
                paymentLifecycleService;
    }

    public void process(
            byte[] rawBody,
            String remoteAddress
    ) {

        properties.validateConfiguration();

        validateBody(
                rawBody
        );

        /*
         * 1. Parse the original form body.
         */
        Map<String, String> fields =
                parser.parse(
                        rawBody
                );

        /*
         * 2. Require the fields needed to
         * authenticate and identify the ITN.
         */
        validateCommonRequiredFields(
                fields
        );

        String paymentStatus =
                fields.get(
                        "payment_status"
                )
                .trim()
                .toUpperCase();

        validatePaymentStatus(
                paymentStatus
        );

        /*
         * A successful payment must contain an
         * amount because SHOP.CO will verify it
         * against the authoritative order total.
         */
        if (STATUS_COMPLETE.equals(
                paymentStatus
        )) {

            require(
                    fields,
                    "amount_gross"
            );
        }

        /*
         * 3. Merchant account check.
         */
        validateMerchant(
                fields
        );

        /*
         * 4. Cryptographic integrity check.
         */
        validateSignature(
                fields
        );

        /*
         * 5. Source network validation when
         * enabled by deployment configuration.
         */
        sourceIpValidator.validate(
                remoteAddress
        );

        /*
         * 6. Confirm the exact received data
         * with PayFast.
         *
         * No DB transaction or row lock exists
         * while this HTTP call is being made.
         */
        validateWithPayFast(
                fields
        );

        /*
         * 7. CANCELLED is authenticated but it
         * does not settle a SHOP.CO order.
         *
         * Browser cancel and ITN cancel are not
         * treated as payment success.
         */
        if (STATUS_CANCELLED.equals(
                paymentStatus
        )) {

            return;
        }

        /*
         * 8. COMPLETE may now enter SHOP.CO's
         * transactional payment lifecycle.
         */
        BigDecimal amount =
                parseAmount(
                        fields.get(
                                "amount_gross"
                        )
                );

        String orderNumber =
                fields.get(
                        "m_payment_id"
                )
                .trim();

        String payFastPaymentId =
                fields.get(
                        "pf_payment_id"
                )
                .trim();

        paymentLifecycleService
                .paymentSucceeded(
                        orderNumber,
                        new PaymentSuccessRequest(
                                PROVIDER,
                                payFastPaymentId,
                                amount,
                                CURRENCY
                        )
                );
    }

    private void validateBody(
            byte[] rawBody
    ) {

        if (rawBody == null
                || rawBody.length == 0
                || rawBody.length
                > MAX_NOTIFICATION_BODY_BYTES) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private void validateCommonRequiredFields(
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
                "signature"
        );
    }

    private void validatePaymentStatus(
            String paymentStatus
    ) {

        if (!STATUS_COMPLETE.equals(
                paymentStatus
        )
                && !STATUS_CANCELLED.equals(
                        paymentStatus
                )) {

            throw new InvalidPayFastNotificationException();
        }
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

        boolean valid =
                signatureService.verify(
                        fields,
                        fields.get(
                                "signature"
                        ),
                        properties
                                .getPassphrase()
                );

        if (!valid) {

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

    private BigDecimal parseAmount(
            String rawAmount
    ) {

        try {

            BigDecimal amount =
                    new BigDecimal(
                            rawAmount
                    );

            if (amount.signum() < 0) {

                throw new InvalidPayFastNotificationException();
            }

            return amount.setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );

        } catch (
                NumberFormatException
                | ArithmeticException exception
        ) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private void require(
            Map<String, String> fields,
            String field
    ) {

        String value =
                fields.get(
                        field
                );

        if (value == null
                || value.isBlank()) {

            throw new InvalidPayFastNotificationException();
        }
    }
}