package com.shopco.newsletter.application;

import com.shopco.shared.exception.InvalidNewsletterUnsubscribeTokenException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

@Service
public class NewsletterUnsubscribeTokenService {

    private static final String HMAC_ALGORITHM =
            "HmacSHA256";

    private static final int MINIMUM_SECRET_LENGTH =
            32;

    private final byte[] secret;

    public NewsletterUnsubscribeTokenService(
            @Value(
                    "${newsletter.unsubscribe.secret}"
            )
            String secret
    ) {

        if (secret == null
                || secret.isBlank()
                || secret.length()
                < MINIMUM_SECRET_LENGTH) {

            throw new IllegalStateException(
                    "Newsletter unsubscribe secret must contain at least 32 characters."
            );
        }

        this.secret =
                secret
                        .getBytes(
                                StandardCharsets.UTF_8
                        );
    }

    /*
     * Token format:
     *
     * subscriberUuid.signature
     *
     * Example:
     *
     * 3b9...a74.Kjf82...
     *
     * The subscriber email is deliberately
     * not placed inside the token.
     */
    public String generateToken(
            UUID subscriberId
    ) {

        if (subscriberId == null) {

            throw new IllegalArgumentException(
                    "Subscriber ID is required."
            );
        }

        String payload =
                subscriberId.toString();

        return payload
                + "."
                + sign(
                        payload
                );
    }

    public UUID verifyAndExtractSubscriberId(
            String token
    ) {

        if (token == null
                || token.isBlank()) {

            throw invalidToken();
        }

        String normalized =
                token.trim();

        if (normalized.length() > 512) {

            throw invalidToken();
        }

        int separator =
                normalized.lastIndexOf('.');

        if (separator <= 0
                || separator
                == normalized.length() - 1) {

            throw invalidToken();
        }

        String payload =
                normalized.substring(
                        0,
                        separator
                );

        String suppliedSignature =
                normalized.substring(
                        separator + 1
                );

        byte[] expectedSignature =
                signBytes(
                        payload
                );

        byte[] actualSignature;

        try {

            actualSignature =
                    Base64
                            .getUrlDecoder()
                            .decode(
                                    suppliedSignature
                            );

        } catch (IllegalArgumentException exception) {

            throw invalidToken();
        }

        /*
         * Constant-time comparison reduces
         * signature timing leakage.
         */
        if (!MessageDigest.isEqual(
                expectedSignature,
                actualSignature
        )) {

            throw invalidToken();
        }

        try {

            return UUID.fromString(
                    payload
            );

        } catch (IllegalArgumentException exception) {

            throw invalidToken();
        }
    }

    private String sign(
            String payload
    ) {

        return Base64
                .getUrlEncoder()
                .withoutPadding()
                .encodeToString(
                        signBytes(
                                payload
                        )
                );
    }

    private byte[] signBytes(
            String payload
    ) {

        try {

            Mac mac =
                    Mac.getInstance(
                            HMAC_ALGORITHM
                    );

            SecretKeySpec key =
                    new SecretKeySpec(
                            secret,
                            HMAC_ALGORITHM
                    );

            mac.init(
                    key
            );

            return mac.doFinal(
                    payload.getBytes(
                            StandardCharsets.UTF_8
                    )
            );

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to generate newsletter unsubscribe token.",
                    exception
            );
        }
    }

    private InvalidNewsletterUnsubscribeTokenException
    invalidToken() {

        return new InvalidNewsletterUnsubscribeTokenException();
    }
}