package com.shopco.payment.payfast;

import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;

@Service
public class PayFastSignatureService {

    /*
     * PayFast Custom Integration field order.
     *
     * IMPORTANT:
     * Custom-payment signatures must NOT be sorted
     * alphabetically.
     *
     * The fields are processed in PayFast's documented
     * payment-field order.
     */
    private static final List<String> PAYMENT_FIELD_ORDER =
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

    /**
     * Generates the signature used when SHOP.CO sends a
     * customer to PayFast.
     *
     * Example:
     *
     * merchant_id=...
     * &merchant_key=...
     * &return_url=...
     * ...
     * &passphrase=...
     *
     * The resulting parameter string is MD5 hashed.
     */
    public String generate(
            Map<String, String> fields,
            String passphrase
    ) {

        StringBuilder parameterString =
                new StringBuilder();

        for (String fieldName : PAYMENT_FIELD_ORDER) {

            String value =
                    fields.get(fieldName);

            if (value == null || value.isBlank()) {
                continue;
            }

            appendParameter(
                    parameterString,
                    fieldName,
                    value
            );
        }

        /*
         * PayFast requires the passphrase to be appended
         * to the END of the payment parameter string.
         *
         * Never include the passphrase as a browser/form
         * field.
         */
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

    /**
     * Verifies the signature received in a PayFast
     * Instant Transaction Notification (ITN).
     *
     * PayFast signs all ITN fields except the
     * "signature" field itself.
     *
     * The passphrase is appended after the ITN
     * parameter string before calculating MD5.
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

        String parameterString =
                createServerValidationString(fields);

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
                md5(stringToHash);

        return constantTimeEquals(
                expectedSignature,
                submittedSignature.trim()
        );
    }

    /**
     * Creates the parameter string that is posted back
     * to PayFast's:
     *
     * /eng/query/validate
     *
     * endpoint.
     *
     * IMPORTANT:
     * - signature is excluded
     * - passphrase is NOT included
     * - all other PayFast ITN fields are included
     * - incoming field order is preserved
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

            if ("signature".equals(key)) {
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

    /**
     * Adds:
     *
     * key=urlEncodedValue
     *
     * to an existing parameter string.
     */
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

    /**
     * Java's URLEncoder gives the form-style encoding
     * PayFast expects:
     *
     * space -> +
     * :     -> %3A
     * /     -> %2F
     */
    private String encode(
            String value
    ) {

        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }

    /**
     * PayFast Custom Integration uses a lowercase
     * MD5 signature.
     */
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

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "MD5 algorithm is unavailable.",
                    exception
            );
        }
    }

    /**
     * Avoid ordinary String.equals for signature
     * comparison.
     */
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