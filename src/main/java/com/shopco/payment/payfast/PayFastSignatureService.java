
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

    /*
     * PayFast payment request fields.
     *
     * Field ordering is important when generating
     * signatures for the payment integration.
     *
     * Do not alphabetically sort these fields.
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

    /*
     * Generate a payment signature when SHOP.CO
     * redirects the customer to PayFast.
     *
     * Only recognised non-blank fields are included,
     * in the defined PayFast payment field order.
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
         * Append the configured merchant passphrase.
         *
         * Never log the passphrase or the
         * complete signature input string.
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

    /*
     * Verify the signature received from PayFast
     * through Instant Transaction Notification.
     *
     * Signature verification is only one part
     * of ITN security validation.
     */
    public boolean verify(
            Map<String, String> fields,
            String submittedSignature,
            String passphrase
    ) {

        if (fields == null
                || fields.isEmpty()
                || submittedSignature == null
                || submittedSignature.isBlank()) {

            return false;
        }

        String normalizedSignature =
                submittedSignature
                        .trim()
                        .toLowerCase(Locale.ROOT);

        /*
         * PayFast MD5 signatures contain exactly
         * 32 hexadecimal characters.
         */
        if (!normalizedSignature.matches(
                "^[0-9a-f]{32}$"
        )) {

            return false;
        }

        String parameterString =
                createServerValidationString(fields);

        String stringToHash =
                parameterString;

        /*
         * Include the configured PayFast passphrase
         * when available.
         */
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

        /*
         * Compare signatures without ordinary
         * early-exit string comparison.
         */
        return constantTimeEquals(
                expectedSignature,
                normalizedSignature
        );
    }

    /*
     * Build the parameter string used for
     * PayFast ITN signature verification.
     *
     * IMPORTANT:
     * The incoming Map must preserve the original
     * field order from the ITN request.
     *
     * The controller/parser should use a
     * LinkedHashMap or another ordered structure.
     *
     * Preserve explicitly empty fields.
     * Exclude null values and the signature field.
     *
     * This maintains compatibility with the
     * existing PayFastSignatureServiceTest.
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

            /*
             * The submitted signature must not
             * be included in its own hash input.
             */
            if ("signature".equals(key)) {
                continue;
            }

            /*
             * FIX:
             *
             * Skip null values only.
             *
             * Empty values must remain in the
             * reconstructed ITN parameter string.
             *
             * Example:
             * empty=
             */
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

    /*
     * Append a parameter using PayFast-compatible
     * URL encoding.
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
                        encode(value.trim())
                );
    }

    /*
     * URL-encode parameter values using UTF-8.
     *
     * Java URLEncoder encodes spaces as '+'.
     */
    private String encode(
            String value
    ) {

        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
    }

    /*
     * SECURITY EXCEPTION — PAYFAST MD5
     *
     * PayFast's documented custom payment
     * integration uses MD5 signatures.
     *
     * MD5 is not collision-resistant and must
     * not be used for passwords, internal tokens,
     * or new Shopco security protocols.
     *
     * This implementation exists solely for
     * PayFast protocol compatibility.
     *
     * Semgrep rule:
     * java.lang.security.audit.crypto.use-of-md5.use-of-md5
     *
     * Suppress only this provider-required
     * MD5 operation.
     */
    private String md5(
            String value
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("MD5"); // nosemgrep: java.lang.security.audit.crypto.use-of-md5.use-of-md5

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

    /*
     * Compare the expected and received signatures
     * without an ordinary early-exit String.equals.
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
