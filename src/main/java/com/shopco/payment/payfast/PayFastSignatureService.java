package com.shopco.payment.payfast;

import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PayFastSignatureService {

    private static final List<String>
            PAYMENT_FIELD_ORDER =
            List.of(
                    "merchant_id",
                    "merchant_key",
                    "return_url",
                    "cancel_url",
                    "notify_url",
                    "notify_method",

                    "name_first",
                    "name_last",
                    "email_address",
                    "cell_number",

                    "m_payment_id",
                    "amount",
                    "item_name",
                    "item_description",

                    "custom_int1",
                    "custom_int2",
                    "custom_int3",
                    "custom_int4",
                    "custom_int5",

                    "custom_str1",
                    "custom_str2",
                    "custom_str3",
                    "custom_str4",
                    "custom_str5",

                    "email_confirmation",
                    "confirmation_address",

                    "currency",
                    "payment_method",

                    "subscription_type",
                    "billing_date",
                    "recurring_amount",
                    "frequency",
                    "cycles",
                    "subscription_notify_email",
                    "subscription_notify_webhook",
                    "subscription_notify_buyer"
            );

    /*
     * Signature generated when SHOP.CO sends the
     * customer to PayFast.
     */
    public String generate(
            Map<String, String> fields,
            String passphrase
    ) {

        StringBuilder parameterString =
                new StringBuilder();

        for (String fieldName
                : PAYMENT_FIELD_ORDER) {

            String value =
                    fields.get(
                            fieldName
                    );

            if (value == null
                    || value.isBlank()) {

                continue;
            }

            appendParameter(
                    parameterString,
                    fieldName,
                    value
            );
        }

        if (passphrase != null
                && !passphrase.isBlank()) {

            appendParameter(
                    parameterString,
                    "passphrase",
                    passphrase
            );
        }

        return md5(
                parameterString.toString()
        );
    }

    /*
     * Verify PayFast's ITN signature.
     */
    public boolean verify(
            Map<String, String> fields,
            String submittedSignature,
            String passphrase
    ) {

        if (submittedSignature == null
                || submittedSignature.isBlank()) {

            return false;
        }

        String normalizedSignature =
                submittedSignature
                        .trim()
                        .toLowerCase(
                                Locale.ROOT
                        );

        /*
         * MD5 signatures are exactly 32
         * hexadecimal characters.
         */
        if (!normalizedSignature.matches(
                "^[0-9a-f]{32}$"
        )) {

            return false;
        }

        String parameterString =
                createServerValidationString(
                        fields
                );

        String stringToHash =
                parameterString;

        if (passphrase != null
                && !passphrase.isBlank()) {

            stringToHash =
                    stringToHash
                            + "&passphrase="
                            + encode(
                                    passphrase.trim()
                            );
        }

        String expectedSignature =
                md5(
                        stringToHash
                );

        return constantTimeEquals(
                expectedSignature,
                normalizedSignature
        );
    }

    /*
     * Used for PayFast server-to-server
     * ITN validation.
     *
     * Incoming field order is preserved.
     */
    public String createServerValidationString(
            Map<String, String> fields
    ) {

        StringBuilder parameterString =
                new StringBuilder();

        for (Map.Entry<String, String> entry
                : fields.entrySet()) {

            String key =
                    entry.getKey();

            String value =
                    entry.getValue();

            if ("signature".equals(
                    key
            )) {

                continue;
            }

            if (value == null) {

                continue;
            }

            appendParameter(
                    parameterString,
                    key,
                    value
            );
        }

        return parameterString.toString();
    }

    private void appendParameter(
            StringBuilder parameterString,
            String key,
            String value
    ) {

        if (!parameterString.isEmpty()) {

            parameterString.append("&");
        }

        parameterString
                .append(key)
                .append("=")
                .append(
                        encode(
                                value.trim()
                        )
                );
    }

    private String encode(
            String value
    ) {

        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }

    private String md5(
            String value
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "MD5"
                    );

            byte[] hash =
                    digest.digest(
                            value.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            StringBuilder result =
                    new StringBuilder();

            for (byte b : hash) {

                result.append(
                        String.format(
                                "%02x",
                                b & 0xff
                        )
                );
            }

            return result.toString();

        } catch (
                NoSuchAlgorithmException exception
        ) {

            throw new IllegalStateException(
                    "MD5 algorithm is unavailable.",
                    exception
            );
        }
    }

    private boolean constantTimeEquals(
            String expected,
            String actual
    ) {

        return MessageDigest.isEqual(
                expected.getBytes(
                        StandardCharsets.UTF_8
                ),
                actual.getBytes(
                        StandardCharsets.UTF_8
                )
        );
    }
}