package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;
import org.springframework.stereotype.Component;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class PayFastNotificationParser {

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

        Map<String, String> fields =
                new LinkedHashMap<>();

        String[] pairs =
                body.split("&");

        for (String pair : pairs) {

            if (pair.isBlank()) {
                continue;
            }

            String[] parts =
                    pair.split(
                            "=",
                            2
                    );

            String key =
                    decode(parts[0]);

            String value =
                    parts.length == 2
                            ? decode(parts[1])
                            : "";

            if (fields.containsKey(key)) {

                throw new InvalidPayFastNotificationException();
            }

            fields.put(
                    key,
                    value
            );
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