package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Deterministic, offline tests for PayFast ITN source-IP validation.
 *
 * The production validator resolves PayFast DNS hosts and caches the results.
 * These tests pre-populate its cache to exercise allow-list decisions without
 * making external DNS requests or depending on PayFast's current IP addresses.
 * DNS refresh, expiry and provider-outage handling require a separately
 * injectable DNS resolver and are intentionally outside this test class.
 */
class PayFastSourceIpValidatorTest {

    private static final String ALLOWED_IPV4 = "192.0.2.10";
    private static final String OTHER_IPV4 = "198.51.100.20";
    private static final String ALLOWED_IPV6 = "2001:db8::10";
    private static final String OTHER_IPV6 = "2001:db8::20";

    @Test
    void validationDisabledAllowsNullAddress() {
        assertDoesNotThrow(() -> validator(false).validate(null));
    }

    @Test
    void validationDisabledAllowsBlankAddress() {
        assertDoesNotThrow(() -> validator(false).validate("   "));
    }

    @Test
    void validationDisabledAllowsUnlistedAddress() {
        assertDoesNotThrow(() -> validator(false).validate(OTHER_IPV4));
    }

    @Test
    void validationEnabledRejectsNullAddress() {
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator(true).validate(null));
    }

    @Test
    void validationEnabledRejectsEmptyAddress() {
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator(true).validate(""));
    }

    @Test
    void validationEnabledRejectsWhitespaceAddress() {
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator(true).validate(" \t "));
    }

    @Test
    void validationEnabledRejectsInvalidAddressSyntax() {
        // Bracketed non-IP text is rejected locally; no external DNS lookup.
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator(true).validate("[not-an-ip]"));
    }

    @Test
    void cachedAllowListAcceptsMatchingIpv4Address() {
        PayFastSourceIpValidator validator = validatorWithCachedAddresses(ALLOWED_IPV4);
        assertDoesNotThrow(() -> validator.validate(ALLOWED_IPV4));
    }

    @Test
    void cachedAllowListRejectsUnlistedIpv4Address() {
        PayFastSourceIpValidator validator = validatorWithCachedAddresses(ALLOWED_IPV4);
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator.validate(OTHER_IPV4));
    }

    @Test
    void cachedAllowListAcceptsNormalizedIpv6Address() throws UnknownHostException {
        String normalized = InetAddress.getByName(ALLOWED_IPV6).getHostAddress();
        PayFastSourceIpValidator validator = validatorWithCachedAddresses(normalized);
        assertDoesNotThrow(() -> validator.validate(ALLOWED_IPV6));
    }

    @Test
    void cachedAllowListRejectsUnlistedIpv6Address() throws UnknownHostException {
        String normalized = InetAddress.getByName(ALLOWED_IPV6).getHostAddress();
        PayFastSourceIpValidator validator = validatorWithCachedAddresses(normalized);
        assertThrows(InvalidPayFastNotificationException.class,
                () -> validator.validate(OTHER_IPV6));
    }

    @Test
    void cachedAllowListAcceptsEitherListedIpv4Address() {
        PayFastSourceIpValidator validator = validatorWithCachedAddresses(
                ALLOWED_IPV4, OTHER_IPV4);
        assertDoesNotThrow(() -> validator.validate(ALLOWED_IPV4));
        assertDoesNotThrow(() -> validator.validate(OTHER_IPV4));
    }

    private static PayFastSourceIpValidator validatorWithCachedAddresses(
            String... allowedAddresses) {
        PayFastSourceIpValidator validator = validator(true);
        ReflectionTestUtils.setField(validator, "cachedAddresses", Set.of(allowedAddresses));
        ReflectionTestUtils.setField(validator, "cacheExpiresAt", Instant.now().plusSeconds(3600));
        return validator;
    }

    private static PayFastSourceIpValidator validator(boolean validationEnabled) {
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
                validationEnabled
        );
        return new PayFastSourceIpValidator(properties);
    }
}
