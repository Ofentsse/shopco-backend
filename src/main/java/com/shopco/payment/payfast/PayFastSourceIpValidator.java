package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import com.shopco.shared.exception.PaymentProviderException;
import org.springframework.stereotype.Component;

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
     * PayFast publishes these DNS entries for
     * infrastructure/IP allow-listing.
     *
     * We resolve them instead of permanently
     * hard-coding IP addresses because their
     * underlying A records may change.
     */
    private static final List<String>
            PAYFAST_HOSTS =
            List.of(
                    "www.payfast.co.za",
                    "api.payfast.co.za",
                    "ips.payfast.co.za",
                    "w1w.payfast.co.za",
                    "w2w.payfast.co.za"
            );

    private static final Duration
            CACHE_DURATION =
            Duration.ofMinutes(15);

    private final PayFastProperties properties;

    private volatile Set<String>
            cachedAddresses =
            Set.of();

    private volatile Instant
            cacheExpiresAt =
            Instant.EPOCH;

    public PayFastSourceIpValidator(
            PayFastProperties properties
    ) {

        this.properties =
                properties;
    }

    public void validate(
            String remoteAddress
    ) {

        if (!properties
                .isSourceIpValidationEnabled()) {

            return;
        }

        if (remoteAddress == null
                || remoteAddress.isBlank()) {

            throw new InvalidPayFastNotificationException();
        }

        String normalizedAddress;

        try {

            normalizedAddress =
                    InetAddress
                            .getByName(
                                    remoteAddress
                            )
                            .getHostAddress();

        } catch (
                UnknownHostException exception
        ) {

            throw new InvalidPayFastNotificationException();
        }

        Set<String> allowedAddresses =
                getAllowedAddresses();

        if (!allowedAddresses.contains(
                normalizedAddress
        )) {

            throw new InvalidPayFastNotificationException();
        }
    }

    private Set<String>
    getAllowedAddresses() {

        Instant now =
                Instant.now();

        if (!cachedAddresses.isEmpty()
                && now.isBefore(
                        cacheExpiresAt
                )) {

            return cachedAddresses;
        }

        synchronized (this) {

            now = Instant.now();

            if (!cachedAddresses.isEmpty()
                    && now.isBefore(
                            cacheExpiresAt
                    )) {

                return cachedAddresses;
            }

            Set<String> resolved =
                    resolveAddresses();

            cachedAddresses =
                    Set.copyOf(
                            resolved
                    );

            cacheExpiresAt =
                    now.plus(
                            CACHE_DURATION
                    );

            return cachedAddresses;
        }
    }

    private Set<String>
    resolveAddresses() {

        Set<String> addresses =
                new HashSet<>();

        for (String hostname
                : PAYFAST_HOSTS) {

            try {

                InetAddress[] resolved =
                        InetAddress
                                .getAllByName(
                                        hostname
                                );

                for (InetAddress address
                        : resolved) {

                    addresses.add(
                            address
                                    .getHostAddress()
                    );
                }

            } catch (
                    UnknownHostException exception
            ) {

                /*
                 * Continue with the other official
                 * PayFast DNS names.
                 */
            }
        }

        if (addresses.isEmpty()) {

            /*
             * DNS/provider infrastructure failure
             * should be retryable rather than
             * treated as proof of an invalid ITN.
             */
            throw new PaymentProviderException(
                    "Unable to validate the PayFast notification source."
            );
        }

        return addresses;
    }
}