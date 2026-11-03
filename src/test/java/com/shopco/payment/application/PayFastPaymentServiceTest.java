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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests for PayFast payment initialization.
 *
 * No database, HTTP call, Docker container or Spring application context is
 * required. The payment-signature algorithm has its own separate tests; here
 * we verify the payment fields provided to that algorithm and to the client.
 */
class PayFastPaymentServiceTest {

    private static final String EMAIL = "jane@example.com";
    private static final String ORDER_NUMBER = "SHOP-2026-0042";
    private static final UUID USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000042");
    private static final String PROCESS_URL =
            "https://sandbox.payfast.co.za/eng/process";
    private static final String VALIDATE_URL =
            "https://sandbox.payfast.co.za/eng/query/validate";
    private static final String RETURN_URL =
            "https://shop.example.test/payfast/return";
    private static final String CANCEL_URL =
            "https://shop.example.test/payfast/cancel";
    private static final String NOTIFY_URL =
            "https://shop.example.test/payfast/notify";
    private static final String MERCHANT_ID = "10000100";
    private static final String MERCHANT_KEY = "test-merchant-key";
    private static final String PASSPHRASE = "test-only-passphrase";
    private static final String SIGNATURE = "test-generated-signature";

    private UserRepository userRepository;
    private OrderRepository orderRepository;
    private PayFastSignatureService signatureService;
    private PayFastPaymentService service;
    private User user;
    private Order order;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        orderRepository = mock(OrderRepository.class);
        signatureService = mock(PayFastSignatureService.class);
        user = mock(User.class);
        order = mock(Order.class);
        service = serviceWith(validProperties());
    }

    @Test
    void initializeReturnsCorrectPaymentProviderUrlAndFields() {
        givenPendingOrder();

        PayFastInitializationResponse result = service.initialize(EMAIL, ORDER_NUMBER);
        Map<String, String> fields = result.fields();

        assertEquals("payfast", result.provider());
        assertEquals(PROCESS_URL, result.paymentUrl());
        assertEquals(MERCHANT_ID, fields.get("merchant_id"));
        assertEquals(MERCHANT_KEY, fields.get("merchant_key"));
        assertEquals(RETURN_URL, fields.get("return_url"));
        assertEquals(CANCEL_URL, fields.get("cancel_url"));
        assertEquals(NOTIFY_URL, fields.get("notify_url"));
        assertEquals("Jane", fields.get("name_first"));
        assertEquals("Smith", fields.get("name_last"));
        assertEquals(EMAIL, fields.get("email_address"));
        assertEquals(ORDER_NUMBER, fields.get("m_payment_id"));
        assertEquals("125.50", fields.get("amount"));
        assertEquals("SHOP.CO Order " + ORDER_NUMBER, fields.get("item_name"));
        assertEquals("Payment for SHOP.CO order " + ORDER_NUMBER,
                fields.get("item_description"));
        assertEquals(SIGNATURE, fields.get("signature"));
    }

    @Test
    void signatureIsGeneratedBeforeItIsAddedToTheOrderedFields() {
        givenPendingOrder();
        AtomicReference<Map<String, String>> dataAtSigning = new AtomicReference<>();
        when(signatureService.generate(anyMap(), eq(PASSPHRASE)))
                .thenAnswer(invocation -> {
                    Map<String, String> fields = invocation.getArgument(0);
                    assertFalse(fields.containsKey("signature"));
                    dataAtSigning.set(new LinkedHashMap<>(fields));
                    return SIGNATURE;
                });

        PayFastInitializationResponse result = service.initialize(EMAIL, ORDER_NUMBER);
        assertNotNull(dataAtSigning.get());
        assertEquals(new ArrayList<>(dataAtSigning.get().keySet()),
                new ArrayList<>(result.fields().keySet()).subList(
                        0, result.fields().size() - 1));
        assertEquals("signature", new ArrayList<>(result.fields().keySet())
                .get(result.fields().size() - 1));
        verify(signatureService).generate(anyMap(), eq(PASSPHRASE));
    }

    @Test
    void fieldsFollowPayFastCustomIntegrationOrder() {
        givenPendingOrder();

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertEquals(List.of(
                        "merchant_id", "merchant_key", "return_url", "cancel_url",
                        "notify_url", "name_first", "name_last", "email_address",
                        "m_payment_id", "amount", "item_name", "item_description",
                        "signature"),
                new ArrayList<>(fields.keySet()));
    }

    @Test
    void returnedFieldsCannotBeModifiedByTheCaller() {
        givenPendingOrder();

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertThrows(UnsupportedOperationException.class,
                () -> fields.put("amount", "0.01"));
        assertThrows(UnsupportedOperationException.class,
                () -> fields.remove("signature"));
    }

    @Test
    void nullOrBlankOptionalCustomerNamesAreOmitted() {
        givenPendingOrder();
        when(order.getDeliveryFirstName()).thenReturn(null);
        when(order.getDeliveryLastName()).thenReturn("   ");

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertFalse(fields.containsKey("name_first"));
        assertFalse(fields.containsKey("name_last"));
        assertEquals(EMAIL, fields.get("email_address"));
    }

    @Test
    void optionalCustomerDetailsAreTrimmed() {
        givenPendingOrder();
        when(user.getEmail()).thenReturn("  customer@example.com  ");

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertEquals("Jane", fields.get("name_first"));
        assertEquals("Smith", fields.get("name_last"));
        assertEquals("customer@example.com", fields.get("email_address"));
    }

    @Test
    void nullEmailIsOmittedFromPayFastFields() {
        givenPendingOrder();
        when(user.getEmail()).thenReturn(null);

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertFalse(fields.containsKey("email_address"));
    }

    @Test
    void integerAmountIsFormattedWithExactlyTwoDecimalPlaces() {
        givenPendingOrder();
        when(order.getTotalAmount()).thenReturn(new BigDecimal("100"));

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertEquals("100.00", fields.get("amount"));
    }

    @Test
    void trailingZeroFractionalAmountIsFormattedWithExactlyTwoDecimalPlaces() {
        givenPendingOrder();
        when(order.getTotalAmount()).thenReturn(new BigDecimal("125.500"));

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertEquals("125.50", fields.get("amount"));
    }

    @Test
    void amountRequiringRoundingIsNotSilentlyChanged() {
        givenPendingOrder();
        when(order.getTotalAmount()).thenReturn(new BigDecimal("125.505"));

        assertThrows(ArithmeticException.class,
                () -> service.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractionsAfterFailedAmountFormatting();
    }

    @Test
    void missingAuthenticatedUserIsRejectedBeforeLookingUpAnOrder() {
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> service.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(orderRepository, signatureService);
    }

    @Test
    void missingOrderForAuthenticatedUserIsRejected() {
        givenAuthenticatedUser();
        when(orderRepository.findByOrderNumberAndUserId(ORDER_NUMBER, USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(OrderNotFoundException.class,
                () -> service.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(signatureService);
    }

    @ParameterizedTest
    @EnumSource(value = OrderStatus.class,
            names = {"PAID", "PAYMENT_FAILED", "CANCELLED"})
    void nonPendingOrderCannotStartAnotherPayment(OrderStatus status) {
        givenPendingOrder();
        when(order.getStatus()).thenReturn(status);

        assertThrows(InvalidOrderStateException.class,
                () -> service.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(signatureService);
    }

    @Test
    void paymentQueryUsesAuthenticatedUsersIdNotJustOrderNumber() {
        givenPendingOrder();

        service.initialize(EMAIL, ORDER_NUMBER);

        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verify(orderRepository).findByOrderNumberAndUserId(ORDER_NUMBER, USER_ID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void missingMerchantIdIsRejectedBeforeDatabaseLookup(String merchantId) {
        PayFastPaymentService invalidService = serviceWith(properties(
                merchantId, MERCHANT_KEY, VALIDATE_URL));

        assertThrows(IllegalStateException.class,
                () -> invalidService.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(userRepository, orderRepository, signatureService);
    }

    @Test
    void missingMerchantKeyIsRejectedBeforeDatabaseLookup() {
        PayFastPaymentService invalidService = serviceWith(properties(
                MERCHANT_ID, "", VALIDATE_URL));

        assertThrows(IllegalStateException.class,
                () -> invalidService.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(userRepository, orderRepository, signatureService);
    }

    @Test
    void missingValidationUrlIsRejectedBeforeDatabaseLookup() {
        PayFastPaymentService invalidService = serviceWith(properties(
                MERCHANT_ID, MERCHANT_KEY, ""));

        assertThrows(IllegalStateException.class,
                () -> invalidService.initialize(EMAIL, ORDER_NUMBER));
        verifyNoInteractions(userRepository, orderRepository, signatureService);
    }

    @Test
    void longItemNamesAndDescriptionsAreTruncatedToGatewayLimits() {
        givenPendingOrder();
        String longOrderNumber = "ORD-" + "x".repeat(300);
        when(order.getOrderNumber()).thenReturn(longOrderNumber);

        Map<String, String> fields = service.initialize(EMAIL, ORDER_NUMBER).fields();

        assertEquals(longOrderNumber, fields.get("m_payment_id"));
        assertEquals(100, fields.get("item_name").length());
        assertEquals(255, fields.get("item_description").length());
        assertTrue(fields.get("item_name").startsWith("SHOP.CO Order "));
        assertTrue(fields.get("item_description")
                .startsWith("Payment for SHOP.CO order "));
    }

    @Test
    void signingFailureIsPropagatedWithoutReturningPaymentData() {
        givenPendingOrder();
        when(signatureService.generate(anyMap(), eq(PASSPHRASE)))
                .thenThrow(new IllegalStateException("Signature unavailable"));

        assertThrows(IllegalStateException.class,
                () -> service.initialize(EMAIL, ORDER_NUMBER));
    }

    private void givenAuthenticatedUser() {
        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(user));
        when(user.getId()).thenReturn(USER_ID);
    }

    private void givenPendingOrder() {
        givenAuthenticatedUser();
        when(orderRepository.findByOrderNumberAndUserId(ORDER_NUMBER, USER_ID))
                .thenReturn(Optional.of(order));
        when(order.getStatus()).thenReturn(OrderStatus.PENDING_PAYMENT);
        when(order.getDeliveryFirstName()).thenReturn("  Jane  ");
        when(order.getDeliveryLastName()).thenReturn("  Smith  ");
        when(user.getEmail()).thenReturn(EMAIL);
        when(order.getOrderNumber()).thenReturn(ORDER_NUMBER);
        when(order.getTotalAmount()).thenReturn(new BigDecimal("125.50"));
        when(signatureService.generate(anyMap(), eq(PASSPHRASE)))
                .thenReturn(SIGNATURE);
    }

    private void verifyNoInteractionsAfterFailedAmountFormatting() {
        // Signature generation must not happen when the amount is invalid.
        verifyNoInteractions(signatureService);
    }

    private PayFastPaymentService serviceWith(PayFastProperties props) {
        return new PayFastPaymentService(
                userRepository, orderRepository, props, signatureService);
    }

    private PayFastProperties validProperties() {
        return properties(MERCHANT_ID, MERCHANT_KEY, VALIDATE_URL);
    }

    private PayFastProperties properties(
            String merchantId, String merchantKey, String validateUrl) {
        return new PayFastProperties(
                true,
                PROCESS_URL,
                validateUrl,
                RETURN_URL,
                CANCEL_URL,
                NOTIFY_URL,
                merchantId,
                merchantKey,
                PASSPHRASE,
                false
        );
    }
}
