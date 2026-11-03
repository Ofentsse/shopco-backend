package com.shopco.payment.payfast;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PayFastSignatureServiceTest {

    // Independent, precomputed MD5 test vectors for the specified field sequences.
    private static final String VALID_ITN_SIGNATURE =
            "9febea14445785ff6f67b93e874ec872";
    private static final String NO_PASSPHRASE_ITN_SIGNATURE =
            "da014b67a51cda45b9d5aed3b38079db";
    private static final String TEST_PASSPHRASE = "test-passphrase";

    private final PayFastSignatureService service = new PayFastSignatureService();

    @Test
    void generateUsesPayFastFieldOrderAndSkipsUnknownOrBlankFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("custom_str1", "A+B");
        fields.put("item_name", " Steel & Concrete ");
        fields.put("ignored_field", "not included");
        fields.put("amount", "120.00");
        fields.put("merchant_id", "10000100");
        fields.put("email_address", "  ");
        fields.put("merchant_key", null);

        // merchant_id=10000100&amount=120.00&item_name=Steel+%26+Concrete&custom_str1=A%2BB
        assertEquals("fdbef3e4ff412dd318c5b9b47000b2b8",
                service.generate(fields, null));
    }

    @Test
    void generateEncodesSpecialCharactersAndTrimsPassphrase() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("custom_str1", "A+B");
        fields.put("item_name", "Steel & Concrete");
        fields.put("amount", "120.00");
        fields.put("merchant_key", "abc123");
        fields.put("merchant_id", "10000100");

        // The passphrase suffix is &passphrase=p%40ss+phrase.
        assertEquals("cfad1a0302be10d2c313ed8f3518f6a5",
                service.generate(fields, " p@ss phrase "));
    }

    @Test
    void generateTreatsBlankPassphraseAsAbsent() {
        Map<String, String> fields = Map.of("merchant_id", "10000100", "amount", "120.00");

        assertEquals(service.generate(fields, null), service.generate(fields, "  "));
    }

    @Test
    void serverValidationStringPreservesOrderAndOmitsSignatureAndNulls() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("m_payment_id", " order-42 ");
        fields.put("amount", " 125.50 ");
        fields.put("item_name", "A & B+ C");
        fields.put("signature", "ignored-signature");
        fields.put("optional", null);
        fields.put("empty", "");

        assertEquals(
                "m_payment_id=order-42&amount=125.50&item_name=A+%26+B%2B+C&empty=",
                service.createServerValidationString(fields)
        );
    }

    @Test
    void verifyAcceptsValidItnSignatureEvenWhenSignatureFieldIsPresent() {
        Map<String, String> fields = validItnFields();
        fields.put("signature", VALID_ITN_SIGNATURE);

        assertTrue(service.verify(fields, VALID_ITN_SIGNATURE, TEST_PASSPHRASE));
    }

    @Test
    void verifyAcceptsUppercaseSignatureWithSurroundingWhitespace() {
        assertTrue(service.verify(validItnFields(),
                "  " + VALID_ITN_SIGNATURE.toUpperCase(java.util.Locale.ROOT) + "  ",
                TEST_PASSPHRASE));
    }

    @Test
    void verifyRejectsTamperedPaymentAmount() {
        Map<String, String> fields = validItnFields();
        fields.put("amount", "125.51");

        assertFalse(service.verify(fields, VALID_ITN_SIGNATURE, TEST_PASSPHRASE));
    }

    @Test
    void verifyRejectsIncorrectPassphrase() {
        assertFalse(service.verify(validItnFields(), VALID_ITN_SIGNATURE, "wrong-passphrase"));
    }

    @Test
    void verifyRejectsMissingOrMalformedSignatures() {
        Map<String, String> fields = validItnFields();

        assertAll(
                () -> assertFalse(service.verify(fields, null, TEST_PASSPHRASE)),
                () -> assertFalse(service.verify(fields, "", TEST_PASSPHRASE)),
                () -> assertFalse(service.verify(fields, "   ", TEST_PASSPHRASE)),
                () -> assertFalse(service.verify(fields, "not-hexadecimal", TEST_PASSPHRASE)),
                () -> assertFalse(service.verify(fields, "abcdef", TEST_PASSPHRASE))
        );
    }

    @Test
    void verifyRejectsIncorrectWellFormedDigest() {
        assertFalse(service.verify(validItnFields(),
                "00000000000000000000000000000000", TEST_PASSPHRASE));
    }

    @Test
    void verifySupportsAbsentOrBlankPassphrase() {
        assertAll(
                () -> assertTrue(service.verify(validItnFields(),
                        NO_PASSPHRASE_ITN_SIGNATURE, null)),
                () -> assertTrue(service.verify(validItnFields(),
                        NO_PASSPHRASE_ITN_SIGNATURE, "  "))
        );
    }

    @Test
    void verifyUsesIncomingFieldOrder() {
        Map<String, String> reordered = new LinkedHashMap<>();
        reordered.put("amount", "125.50");
        reordered.put("merchant_id", "10000100");
        reordered.put("m_payment_id", "order-42");
        reordered.put("payment_status", "COMPLETE");

        assertFalse(service.verify(reordered, VALID_ITN_SIGNATURE, TEST_PASSPHRASE));
    }

    private static Map<String, String> validItnFields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("merchant_id", "10000100");
        fields.put("m_payment_id", "order-42");
        fields.put("amount", "125.50");
        fields.put("payment_status", "COMPLETE");
        return fields;
    }
}
