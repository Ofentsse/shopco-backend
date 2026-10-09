package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import org.springframework.stereotype.Component;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PayFastNotificationParser {

    private static final int MAX_FIELDS = 64;

    public Map<String, String> parse(
            byte[] rawBody
    ) {

        if (rawBody == null
                || rawBody.length == 0) {

            throw new InvalidPayFastNotificationException();
        }

        String body =
                new String(
                        rawBody,
                        StandardCharsets.UTF_8
                );

        if (body.isBlank()) {

            throw new InvalidPayFastNotificationException();
        }

        String[] pairs =
                body.split(
                        "&",
                        -1
                );

        if (pairs.length > MAX_FIELDS) {

            throw new InvalidPayFastNotificationException();
        }

        Map<String, String> fields =
                new LinkedHashMap<>();

        for (String pair : pairs) {

            int separator =
                    pair.indexOf('=');

            if (separator <= 0) {

                throw new InvalidPayFastNotificationException();
            }

            String key =
                    decode(
                            pair.substring(
                                    0,
                                    separator
                            )
                    );

            String value =
                    decode(
                            pair.substring(
                                    separator + 1
                            )
                    );

            if (key.isBlank()
                    || !key.matches(
                            "^[A-Za-z0-9_]+$"
                    )) {

                throw new InvalidPayFastNotificationException();
            }

            /*
             * Duplicate form keys are rejected.
             *
             * This avoids ambiguous signature/
             * canonicalisation behaviour.
             */
            if (fields.putIfAbsent(
                    key,
                    value
            ) != null) {

                throw new InvalidPayFastNotificationException();
            }
        }

        return fields;
    }

    private String decode(
            String value
    ) {

        try {

            return URLDecoder.decode(
                    value,
                    StandardCharsets.UTF_8
            );

        } catch (IllegalArgumentException exception) {

            throw new InvalidPayFastNotificationException();
        }
    }
}