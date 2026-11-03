
package com.shopco.payment.payfast;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PayFastPropertiesProductionTest {

    /*
     * =====================================================
     * PAYFAST ENDPOINTS
     * =====================================================
     */

    private static final String SANDBOX_PROCESS =
            "https://sandbox.payfast.co.za/eng/process";

    private static final String SANDBOX_VALIDATE =
            "https://sandbox.payfast.co.za/eng/query/validate";

    private static final String LIVE_PROCESS =
            "https://www.payfast.co.za/eng/process";

    private static final String LIVE_VALIDATE =
            "https://www.payfast.co.za/eng/query/validate";

    /*
     * =====================================================
     * TEST CALLBACK URLS
     * =====================================================
     */

    private static final String RETURN_URL =
            "https://shopco.example.com/api/v1/payments/payfast/return";

    private static final String CANCEL_URL =
            "https://shopco.example.com/api/v1/payments/payfast/cancel";

    private static final String NOTIFY_URL =
            "https://shopco.example.com/api/v1/payments/payfast/notify";

    /*
     * =====================================================
     * TEST 1
     * VALID PRODUCTION CONFIGURATION
     * =====================================================
     */

    @Test
    void validProductionConfigurationShouldPass() {

        PayFastProperties properties =
                createProperties(
                        false,
                        LIVE_PROCESS,
                        LIVE_VALIDATE,
                        NOTIFY_URL,
                        true
                );

        assertDoesNotThrow(
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 2
     * VALID SANDBOX CONFIGURATION
     * =====================================================
     */

    @Test
    void validSandboxConfigurationShouldPass() {

        PayFastProperties properties =
                createProperties(
                        true,
                        SANDBOX_PROCESS,
                        SANDBOX_VALIDATE,
                        NOTIFY_URL,
                        false
                );

        assertDoesNotThrow(
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 3
     * REJECT SANDBOX PROCESS URL IN PRODUCTION
     * =====================================================
     */

    @Test
    void productionMustRejectSandboxProcessUrl() {

        PayFastProperties properties =
                createProperties(
                        false,
                        SANDBOX_PROCESS,
                        LIVE_VALIDATE,
                        NOTIFY_URL,
                        true
                );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 4
     * REJECT SANDBOX VALIDATION URL IN PRODUCTION
     * =====================================================
     */

    @Test
    void productionMustRejectSandboxValidationUrl() {

        PayFastProperties properties =
                createProperties(
                        false,
                        LIVE_PROCESS,
                        SANDBOX_VALIDATE,
                        NOTIFY_URL,
                        true
                );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 5
     * REQUIRE SOURCE IP VALIDATION IN PRODUCTION
     * =====================================================
     */

    @Test
    void productionMustRequireSourceIpValidation() {

        PayFastProperties properties =
                createProperties(
                        false,
                        LIVE_PROCESS,
                        LIVE_VALIDATE,
                        NOTIFY_URL,
                        false
                );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 6
     * REJECT HTTP CALLBACK URL IN PRODUCTION
     * =====================================================
     */

    @Test
    void productionMustRejectHttpNotifyUrl() {

        PayFastProperties properties =
                createProperties(
                        false,
                        LIVE_PROCESS,
                        LIVE_VALIDATE,
                        "http://shopco.example.com/api/v1/payments/payfast/notify",
                        true
                );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST 7
     * REJECT MALFORMED CALLBACK URL
     * =====================================================
     */

    @Test
    void productionMustRejectInvalidNotifyUrl() {

        PayFastProperties properties =
                createProperties(
                        false,
                        LIVE_PROCESS,
                        LIVE_VALIDATE,
                        "not-a-valid-url",
                        true
                );

        assertThrows(
                IllegalStateException.class,
                properties::validateConfiguration
        );
    }

    /*
     * =====================================================
     * TEST CONFIGURATION FACTORY
     * =====================================================
     *
     * Test credentials are placeholders.
     *
     * Never use real PayFast credentials
     * inside unit tests.
     */

    private PayFastProperties createProperties(
            boolean sandbox,
            String processUrl,
            String validateUrl,
            String notifyUrl,
            boolean sourceIpValidationEnabled
    ) {

        return new PayFastProperties(
                sandbox,
                processUrl,
                validateUrl,
                RETURN_URL,
                CANCEL_URL,
                notifyUrl,
                "test-merchant-id",
                "test-merchant-key",
                "test-passphrase",
                sourceIpValidationEnabled
        );
    }
}
