package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import com.shopco.shared.exception.PaymentProviderException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;

/**
 * Offline tests of the PayFast source-IP DNS refresh and failure paths.
 *
 * Unlike PayFastSourceIpValidatorTest, these tests do not pre-populate a valid
 * cache. Mockito intercepts only the static InetAddress calls on the test
 * thread; no requests are sent to the real PayFast DNS hosts.
 */
class PayFastSourceIpValidatorDnsTest {

    private static final String ALLOWED_IP = "192.0.2.10";
    private static final String OTHER_IP = "198.51.100.20";
    private static final String STALE_IP = "203.0.113.30";

    private static final List<String> PAYFAST_HOSTS = List.of(
            "www.payfast.co.za",
            "api.payfast.co.za",
            "ips.payfast.co.za",
            "w1w.payfast.co.za",
            "w2w.payfast.co.za"
    );

    @Test
    void emptyCacheResolvesOfficialHostsAndAcceptsListedAddress() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress allowed = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, ALLOWED_IP, allowed);
            stubAllHosts(dns, allowed);

            assertDoesNotThrow(() -> validator.validate(ALLOWED_IP));
            for (String host : PAYFAST_HOSTS) {
                dns.verify(() -> InetAddress.getAllByName(host), times(1));
            }
        }

        assertEquals(Set.of(ALLOWED_IP), ReflectionTestUtils.getField(validator, "cachedAddresses"));
    }

    @Test
    void recentlyPopulatedCacheAvoidsRepeatedDnsResolutions() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress allowed = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, ALLOWED_IP, allowed);
            stubAllHosts(dns, allowed);

            validator.validate(ALLOWED_IP);
            validator.validate(ALLOWED_IP);

            for (String host : PAYFAST_HOSTS) {
                dns.verify(() -> InetAddress.getAllByName(host), times(1));
            }
        }
    }

    @Test
    void expiredCacheIsRefreshedAndStaleAddressIsRejected() throws Exception {
        PayFastSourceIpValidator validator = validator();
        ReflectionTestUtils.setField(validator, "cachedAddresses", Set.of(STALE_IP));
        ReflectionTestUtils.setField(validator, "cacheExpiresAt", Instant.EPOCH);
        InetAddress stale = numericAddress(STALE_IP);
        InetAddress fresh = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, STALE_IP, stale);
            stubAllHosts(dns, fresh);

            assertThrows(InvalidPayFastNotificationException.class,
                    () -> validator.validate(STALE_IP));
        }

        assertEquals(Set.of(ALLOWED_IP), ReflectionTestUtils.getField(validator, "cachedAddresses"));
        Instant expiry = (Instant) ReflectionTestUtils.getField(validator, "cacheExpiresAt");
        assertTrue(expiry.isAfter(Instant.now()));
    }

    @Test
    void expiredCacheCanBeRefreshedAgain() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress allowed = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, ALLOWED_IP, allowed);
            stubAllHosts(dns, allowed);

            validator.validate(ALLOWED_IP);
            ReflectionTestUtils.setField(validator, "cacheExpiresAt", Instant.EPOCH);
            validator.validate(ALLOWED_IP);

            for (String host : PAYFAST_HOSTS) {
                dns.verify(() -> InetAddress.getAllByName(host), times(2));
            }
        }
    }

    @Test
    void oneUnresolvableOfficialHostDoesNotPreventValidation() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress allowed = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, ALLOWED_IP, allowed);
            stubAllHosts(dns, allowed);
            dns.when(() -> InetAddress.getAllByName(PAYFAST_HOSTS.get(0)))
                    .thenThrow(new UnknownHostException("simulated provider DNS failure"));

            assertDoesNotThrow(() -> validator.validate(ALLOWED_IP));
        }
    }

    @Test
    void allOfficialHostsFailingDnsProducesRetryableProviderError() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress client = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, ALLOWED_IP, client);
            for (String host : PAYFAST_HOSTS) {
                dns.when(() -> InetAddress.getAllByName(host))
                        .thenThrow(new UnknownHostException("simulated DNS outage"));
            }

            assertThrows(PaymentProviderException.class,
                    () -> validator.validate(ALLOWED_IP));
        }

        assertEquals(Set.of(), ReflectionTestUtils.getField(validator, "cachedAddresses"));
        assertEquals(Instant.EPOCH, ReflectionTestUtils.getField(validator, "cacheExpiresAt"));
    }

    @Test
    void resolvedHostsDoNotAuthorizeUnlistedClientIp() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress client = numericAddress(OTHER_IP);
        InetAddress allowed = numericAddress(ALLOWED_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, OTHER_IP, client);
            stubAllHosts(dns, allowed);

            assertThrows(InvalidPayFastNotificationException.class,
                    () -> validator.validate(OTHER_IP));
        }
    }

    @Test
    void multipleAndDuplicateDnsRecordsAreDeduplicatedAndAllowed() throws Exception {
        PayFastSourceIpValidator validator = validator();
        InetAddress allowed = numericAddress(ALLOWED_IP);
        InetAddress other = numericAddress(OTHER_IP);

        try (MockedStatic<InetAddress> dns = mockStatic(InetAddress.class)) {
            stubClientAddress(dns, OTHER_IP, other);
            for (String host : PAYFAST_HOSTS) {
                dns.when(() -> InetAddress.getAllByName(host))
                        .thenReturn(new InetAddress[]{allowed, allowed, other});
            }

            assertDoesNotThrow(() -> validator.validate(OTHER_IP));
        }

        assertEquals(Set.of(ALLOWED_IP, OTHER_IP),
                ReflectionTestUtils.getField(validator, "cachedAddresses"));
    }

    private static InetAddress numericAddress(String ip) throws UnknownHostException {
        // Create numeric addresses before opening the InetAddress static mock.
        return InetAddress.getByName(ip);
    }

    private static void stubClientAddress(MockedStatic<InetAddress> dns,
                                          String text, InetAddress parsed) {
        dns.when(() -> InetAddress.getByName(text)).thenReturn(parsed);
    }

    private static void stubAllHosts(MockedStatic<InetAddress> dns,
                                     InetAddress address) {
        for (String host : PAYFAST_HOSTS) {
            dns.when(() -> InetAddress.getAllByName(host))
                    .thenReturn(new InetAddress[]{address});
        }
    }

    private static PayFastSourceIpValidator validator() {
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
                true
        );
        return new PayFastSourceIpValidator(properties);
    }
}
