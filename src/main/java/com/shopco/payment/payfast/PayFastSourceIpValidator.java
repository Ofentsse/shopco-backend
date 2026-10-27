
package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import com.shopco.shared.exception.PaymentProviderException;

import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Component
public class PayFastSourceIpValidator {

    /*
     * =====================================================
     * OFFICIAL PAYFAST HOSTNAMES
     * =====================================================
     *
     * Resolve the configured PayFast hostnames
     * to determine the current allowlisted IPs.
     */

    private static final List<String> PAYFAST_HOSTS =
            List.of(
                    "www.payfast.co.za",
                    "api.payfast.co.za",
                    "ips.payfast.co.za",
                    "w1w.payfast.co.za",
                    "w2w.payfast.co.za"
            );

    private static final Duration CACHE_DURATION =
            Duration.ofMinutes(15);

    private final PayFastProperties properties;

    private volatile Set<String> cachedAddresses =
            Set.of();

    private volatile Instant cacheExpiresAt =
            Instant.EPOCH;

    public PayFastSourceIpValidator(
            PayFastProperties properties
    ) {
        this.properties = properties;
    }

    /*
     * =====================================================
     * VALIDATE INCOMING SOURCE IP
     * =====================================================
     *
     * Security requirements:
     *
     * 1. Require a valid IP address literal.
     * 2. Reject hostnames and malformed input.
     * 3. Normalize the validated IP.
     * 4. Compare it with the PayFast allowlist.
     *
     * Never pass an untrusted forwarded header
     * directly to this validator.
     */

    public void validate(
            String remoteAddress
    ) {

        if (!properties.isSourceIpValidationEnabled()) {
            return;
        }

        if (remoteAddress == null
                || remoteAddress.isBlank()) {

            throw new InvalidPayFastNotificationException();
        }

        String ipAddress =
                remoteAddress.trim();

        /*
         * Reject anything that is not an
         * IPv4 or IPv6 literal.
         *
         * Also reject scoped address strings.
         */
        if (ipAddress.contains("%")
                || !isIpLiteral(ipAddress)) {

            throw new InvalidPayFastNotificationException();
        }

        final String normalizedAddress;

        try {

            /*
             * Compatibility:
             *
             * Existing DNS tests mock
             * InetAddress.getByName().
             *
             * This method is safe here because
             * isIpLiteral() has already rejected
             * hostnames.
             *
             * Java treats a valid literal as an
             * address without hostname resolution.
             */
            normalizedAddress =
                    InetAddress
                            .getByName(ipAddress)
                            .getHostAddress();

        } catch (UnknownHostException exception) {

            throw new InvalidPayFastNotificationException();
        }

        Set<String> allowedAddresses =
                getAllowedAddresses();

        if (!allowedAddresses.contains(normalizedAddress)) {

            throw new InvalidPayFastNotificationException();
        }
    }

    /*
     * =====================================================
     * IP LITERAL VALIDATION
     * =====================================================
     *
     * Use Inet4Address and Inet6Address directly
     * to avoid interfering with existing static
     * mocks of InetAddress.
     *
     * These parsers do not perform DNS lookups.
     */

    private boolean isIpLiteral(
            String value
    ) {

        try {

            Inet4Address.ofLiteral(value);
            return true;

        } catch (IllegalArgumentException exception) {

            // Not a valid IPv4 literal.
        }

        try {

            Inet6Address.ofLiteral(value);
            return true;

        } catch (IllegalArgumentException exception) {

            // Not a valid IPv6 literal.
            return false;
        }
    }

    /*
     * =====================================================
     * GET ALLOWED ADDRESSES
     * =====================================================
     *
     * Cache resolved PayFast addresses for
     * 15 minutes to reduce DNS lookups.
     */

    private Set<String> getAllowedAddresses() {

        Instant now =
                Instant.now();

        if (!cachedAddresses.isEmpty()
                && now.isBefore(cacheExpiresAt)) {

            return cachedAddresses;
        }

        synchronized (this) {

            now = Instant.now();

            if (!cachedAddresses.isEmpty()
                    && now.isBefore(cacheExpiresAt)) {

                return cachedAddresses;
            }

            Set<String> resolved =
                    resolveAddresses();

            cachedAddresses =
                    Set.copyOf(resolved);

            cacheExpiresAt =
                    now.plus(CACHE_DURATION);

            return cachedAddresses;
        }
    }

    /*
     * =====================================================
     * RESOLVE PAYFAST DNS RECORDS
     * =====================================================
     *
     * Continue if an individual hostname fails.
     *
     * If all hostnames fail, do not disable
     * validation or permit the request.
     */

    private Set<String> resolveAddresses() {

        Set<String> addresses =
                new HashSet<>();

        for (String hostname : PAYFAST_HOSTS) {

            try {

                InetAddress[] resolved =
                        InetAddress.getAllByName(
                                hostname
                        );

                for (InetAddress address : resolved) {

                    addresses.add(
                            address.getHostAddress()
                    );
                }

            } catch (UnknownHostException exception) {

                // Try the next configured hostname.
            }
        }

        if (addresses.isEmpty()) {

            throw new PaymentProviderException(
                    "Unable to validate the PayFast notification source."
            );
        }

        return addresses;
    }
}
