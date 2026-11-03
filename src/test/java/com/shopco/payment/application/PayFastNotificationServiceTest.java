package com.shopco.payment.application;

import com.shopco.order.api.PaymentSuccessRequest;
import com.shopco.order.application.PaymentLifecycleService;
import com.shopco.payment.payfast.PayFastNotificationParser;
import com.shopco.payment.payfast.PayFastProperties;
import com.shopco.payment.payfast.PayFastSignatureService;
import com.shopco.payment.payfast.PayFastSourceIpValidator;
import com.shopco.payment.payfast.PayFastValidationClient;
import com.shopco.shared.exception.InvalidPayFastNotificationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests PayFast ITN validation at the application-service boundary.
 * Real form parsing and PayFastProperties are used; external I/O and the
 * transactional payment lifecycle are mocked. No Spring context or Docker.
 */
class PayFastNotificationServiceTest {

    private static final String REMOTE_IP = "196.1.1.1";
    private static final String VALIDATION_BODY = "canonical-payload-for-payfast";

    private PayFastSignatureService signatureService;
    private PayFastValidationClient validationClient;
    private PayFastSourceIpValidator sourceIpValidator;
    private PaymentLifecycleService paymentLifecycleService;
    private PayFastNotificationService service;

    @BeforeEach
    void setUp() {
        signatureService = mock(PayFastSignatureService.class);
        validationClient = mock(PayFastValidationClient.class);
        sourceIpValidator = mock(PayFastSourceIpValidator.class);
        paymentLifecycleService = mock(PaymentLifecycleService.class);

        PayFastProperties properties = new PayFastProperties(
                true,
                "https://sandbox.payfast.co.za/eng/process",
                "https://sandbox.payfast.co.za/eng/query/validate",
                "http://localhost:8080/payments/return",
                "http://localhost:8080/payments/cancel",
                "http://localhost:8080/payments/notify",
                "10000100",
                "test-merchant-key",
                "test-passphrase",
                false
        );

        service = new PayFastNotificationService(
                new PayFastNotificationParser(),
                signatureService,
                validationClient,
                sourceIpValidator,
                properties,
                paymentLifecycleService
        );

        // Other tests exercise the actual signature calculation separately.
        when(signatureService.verify(anyMap(), anyString(), eq("test-passphrase")))
                .thenReturn(true);
        when(signatureService.createServerValidationString(anyMap()))
                .thenReturn(VALIDATION_BODY);
        when(validationClient.validate(VALIDATION_BODY)).thenReturn(true);
    }

    @Test
    void completeNotificationSettlesCorrectOrderWithNormalizedAmount() {
        service.process(form(completeFields()), REMOTE_IP);

        ArgumentCaptor<PaymentSuccessRequest> event =
                ArgumentCaptor.forClass(PaymentSuccessRequest.class);
        verify(paymentLifecycleService).paymentSucceeded(eq("ORDER-42"), event.capture());

        PaymentSuccessRequest request = event.getValue();
        assertEquals("payfast", request.provider());
        assertEquals("PF-123", request.eventId());
        assertEquals(new BigDecimal("125.50"), request.amount());
        assertEquals("ZAR", request.currency());

        verify(sourceIpValidator).validate(REMOTE_IP);
        verify(validationClient).validate(VALIDATION_BODY);
    }

    @Test
    void cancelledNotificationMustBeAuthenticatedButNeverSettleTheOrder() {
        Map<String, String> fields = completeFields();
        fields.put("payment_status", "CANCELLED");
        fields.remove("amount_gross"); // Amount is required only for COMPLETE.

        service.process(form(fields), REMOTE_IP);

        verify(signatureService).verify(anyMap(), eq("test-signature"), eq("test-passphrase"));
        verify(sourceIpValidator).validate(REMOTE_IP);
        verify(validationClient).validate(VALIDATION_BODY);
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void completeStatusMayHaveMixedCaseAndWhitespace() {
        Map<String, String> fields = completeFields();
        fields.put("payment_status", " complete ");

        service.process(form(fields), REMOTE_IP);

        verify(paymentLifecycleService).paymentSucceeded(eq("ORDER-42"),
                org.mockito.ArgumentMatchers.any(PaymentSuccessRequest.class));
    }

    @Test
    void integerAmountIsNormalizedToTwoDecimalPlaces() {
        Map<String, String> fields = completeFields();
        fields.put("amount_gross", "100");

        service.process(form(fields), REMOTE_IP);

        ArgumentCaptor<PaymentSuccessRequest> request =
                ArgumentCaptor.forClass(PaymentSuccessRequest.class);
        verify(paymentLifecycleService).paymentSucceeded(eq("ORDER-42"), request.capture());
        assertEquals(new BigDecimal("100.00"), request.getValue().amount());
    }

    @Test
    void nullBodyIsRejectedBeforeParsingOrPaymentUpdates() {
        assertInvalid(null);
        verifyNoInteractions(signatureService, validationClient, sourceIpValidator,
                paymentLifecycleService);
    }

    @Test
    void emptyBodyIsRejected() {
        assertInvalid(new byte[0]);
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void bodyLargerThan64KiBIsRejected() {
        assertInvalid(new byte[64 * 1024 + 1]);
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void duplicateFormKeysAreRejectedByTheRealParser() {
        byte[] duplicateBody = (
                "m_payment_id=ORDER-42&m_payment_id=OTHER&pf_payment_id=PF-123"
        ).getBytes(StandardCharsets.UTF_8);

        assertInvalid(duplicateBody);
        verifyNoInteractions(paymentLifecycleService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "m_payment_id", "pf_payment_id", "payment_status",
            "merchant_id", "signature"
    })
    void missingCommonRequiredFieldIsRejected(String missingField) {
        Map<String, String> fields = completeFields();
        fields.remove(missingField);

        assertInvalid(form(fields));
        verifyNoInteractions(paymentLifecycleService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "m_payment_id", "pf_payment_id", "payment_status",
            "merchant_id", "signature"
    })
    void blankCommonRequiredFieldIsRejected(String blankField) {
        Map<String, String> fields = completeFields();
        fields.put(blankField, "  ");

        assertInvalid(form(fields));
        verifyNoInteractions(paymentLifecycleService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PENDING", "FAILED", "PROCESSING", "REFUNDED", "UNKNOWN"})
    void unsupportedPaymentStatusIsRejected(String status) {
        Map<String, String> fields = completeFields();
        fields.put("payment_status", status);

        assertInvalid(form(fields));
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void completeWithoutAmountIsRejected() {
        Map<String, String> fields = completeFields();
        fields.remove("amount_gross");

        assertInvalid(form(fields));
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void wrongMerchantIdIsRejected() {
        Map<String, String> fields = completeFields();
        fields.put("merchant_id", "SOME-OTHER-MERCHANT");

        assertInvalid(form(fields));
        verifyNoInteractions(signatureService, validationClient, paymentLifecycleService);
    }

    @Test
    void signatureVerificationFailureIsRejectedBeforeContactingPayFast() {
        when(signatureService.verify(anyMap(), anyString(), eq("test-passphrase")))
                .thenReturn(false);

        assertInvalid(form(completeFields()));
        verifyNoInteractions(validationClient, paymentLifecycleService);
    }

    @Test
    void untrustedSourceIpIsRejectedBeforeServerValidation() {
        doThrow(new InvalidPayFastNotificationException())
                .when(sourceIpValidator).validate(REMOTE_IP);

        assertInvalid(form(completeFields()));
        verifyNoInteractions(validationClient, paymentLifecycleService);
    }

    @Test
    void unsuccessfulPayFastServerValidationIsRejected() {
        when(validationClient.validate(VALIDATION_BODY)).thenReturn(false);

        assertInvalid(form(completeFields()));
        verifyNoInteractions(paymentLifecycleService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-number", "-0.01", "12.345", ""})
    void malformedOrNegativeAmountIsRejected(String amount) {
        Map<String, String> fields = completeFields();
        fields.put("amount_gross", amount);

        assertInvalid(form(fields));
        verifyNoInteractions(paymentLifecycleService);
    }

    @Test
    void zeroAmountIsRepresentedPreciselyButMustStillBeCheckedByPaymentLifecycle() {
        Map<String, String> fields = completeFields();
        fields.put("amount_gross", "0.00");

        service.process(form(fields), REMOTE_IP);

        ArgumentCaptor<PaymentSuccessRequest> event =
                ArgumentCaptor.forClass(PaymentSuccessRequest.class);
        verify(paymentLifecycleService).paymentSucceeded(eq("ORDER-42"), event.capture());
        assertEquals(new BigDecimal("0.00"), event.getValue().amount());
    }

    private void assertInvalid(byte[] rawBody) {
        assertThrows(InvalidPayFastNotificationException.class,
                () -> service.process(rawBody, REMOTE_IP));
    }

    private static Map<String, String> completeFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("m_payment_id", "ORDER-42");
        fields.put("pf_payment_id", "PF-123");
        fields.put("payment_status", "COMPLETE");
        fields.put("merchant_id", "10000100");
        fields.put("amount_gross", "125.50");
        fields.put("signature", "test-signature");
        return fields;
    }

    private static byte[] form(Map<String, String> fields) {
        String encoded = fields.entrySet().stream()
                .map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return encoded.getBytes(StandardCharsets.UTF_8);
    }
}
