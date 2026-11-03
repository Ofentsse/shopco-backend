
package com.shopco.payment.payfast;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;

@Component
public class PayFastProperties {

    /*
     * =====================================================
     * OFFICIAL PAYFAST ENDPOINTS
     * =====================================================
     */

    private static final String SANDBOX_PROCESS_URL =
            "https://sandbox.payfast.co.za/eng/process";

    private static final String SANDBOX_VALIDATE_URL =
            "https://sandbox.payfast.co.za/eng/query/validate";

    private static final String LIVE_PROCESS_URL =
            "https://www.payfast.co.za/eng/process";

    private static final String LIVE_VALIDATE_URL =
            "https://www.payfast.co.za/eng/query/validate";

    /*
     * =====================================================
     * CONFIGURATION FIELDS
     * =====================================================
     */

    private final boolean sandbox;

    private final String processUrl;
    private final String validateUrl;

    private final String returnUrl;
    private final String cancelUrl;
    private final String notifyUrl;

    private final String merchantId;
    private final String merchantKey;
    private final String passphrase;

    private final boolean sourceIpValidationEnabled;

    /*
     * =====================================================
     * CONSTRUCTOR
     * =====================================================
     */

    public PayFastProperties(

            @Value("${payments.payfast.sandbox:true}")
            boolean sandbox,

            @Value("${payments.payfast.process-url}")
            String processUrl,

            @Value("${payments.payfast.validate-url}")
            String validateUrl,

            @Value("${payments.payfast.return-url}")
            String returnUrl,

            @Value("${payments.payfast.cancel-url}")
            String cancelUrl,

            @Value("${payments.payfast.notify-url}")
            String notifyUrl,

            @Value("${payments.payfast.merchant-id:}")
            String merchantId,

            @Value("${payments.payfast.merchant-key:}")
            String merchantKey,

            @Value("${payments.payfast.passphrase:}")
            String passphrase,

            @Value(
                    "${payments.payfast.source-ip-validation-enabled:false}"
            )
            boolean sourceIpValidationEnabled
    ) {

        this.sandbox = sandbox;

        this.processUrl = processUrl;
        this.validateUrl = validateUrl;

        this.returnUrl = returnUrl;
        this.cancelUrl = cancelUrl;
        this.notifyUrl = notifyUrl;

        this.merchantId = merchantId;
        this.merchantKey = merchantKey;
        this.passphrase = passphrase;

        this.sourceIpValidationEnabled =
                sourceIpValidationEnabled;
    }

    /*
     * =====================================================
     * GETTERS
     * =====================================================
     */

    public boolean isSandbox() {
        return sandbox;
    }

    public String getProcessUrl() {
        return processUrl;
    }

    public String getValidateUrl() {
        return validateUrl;
    }

    public String getReturnUrl() {
        return returnUrl;
    }

    public String getCancelUrl() {
        return cancelUrl;
    }

    public String getNotifyUrl() {
        return notifyUrl;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getMerchantKey() {
        return merchantKey;
    }

    public String getPassphrase() {
        return passphrase;
    }

    public boolean isSourceIpValidationEnabled() {
        return sourceIpValidationEnabled;
    }

    /*
     * =====================================================
     * VALIDATE PAYFAST CONFIGURATION
     * =====================================================
     *
     * Prevent incomplete or unsafe payment
     * configuration.
     *
     * Called by:
     *
     * PayFastPaymentService
     * PayFastNotificationService
     *
     * Production configuration must:
     *
     * 1. Use live PayFast endpoints.
     * 2. Use HTTPS callback URLs.
     * 3. Enable source IP validation.
     * 4. Provide merchant credentials.
     */

    public void validateConfiguration() {

        /*
         * Merchant credentials.
         */
        requireConfigured(
                merchantId,
                "PayFast merchant ID"
        );

        requireConfigured(
                merchantKey,
                "PayFast merchant key"
        );

        /*
         * Payment endpoints.
         */
        requireConfigured(
                processUrl,
                "PayFast process URL"
        );

        requireConfigured(
                validateUrl,
                "PayFast validation URL"
        );

        /*
         * Callback URLs.
         */
        requireConfigured(
                returnUrl,
                "PayFast return URL"
        );

        requireConfigured(
                cancelUrl,
                "PayFast cancel URL"
        );

        requireConfigured(
                notifyUrl,
                "PayFast notify URL"
        );

        /*
         * Prevent mixing sandbox and
         * production endpoints.
         */
        validateEnvironment();

        /*
         * Validate callback URL schemes
         * and structure.
         */
        validateCallbackUrl(
                returnUrl,
                "PayFast return URL"
        );

        validateCallbackUrl(
                cancelUrl,
                "PayFast cancel URL"
        );

        validateCallbackUrl(
                notifyUrl,
                "PayFast notify URL"
        );

        /*
         * Require source IP validation
         * when live payments are enabled.
         */
        if (!sandbox && !sourceIpValidationEnabled) {

            throw new IllegalStateException(
                    "PayFast source-IP validation must be enabled for live payments."
            );
        }
    }

    /*
     * =====================================================
     * REQUIRED CONFIGURATION VALUE
     * =====================================================
     */

    private void requireConfigured(
            String value,
            String description
    ) {

        if (value == null || value.isBlank()) {

            throw new IllegalStateException(
                    description + " is not configured."
            );
        }
    }

    /*
     * =====================================================
     * ENVIRONMENT VALIDATION
     * =====================================================
     *
     * Sandbox mode must use sandbox URLs.
     *
     * Production mode must use live URLs.
     *
     * This prevents accidental requests to
     * the wrong PayFast environment.
     */

    private void validateEnvironment() {

        String expectedProcessUrl =
                sandbox
                        ? SANDBOX_PROCESS_URL
                        : LIVE_PROCESS_URL;

        String expectedValidateUrl =
                sandbox
                        ? SANDBOX_VALIDATE_URL
                        : LIVE_VALIDATE_URL;

        if (!expectedProcessUrl.equals(processUrl)) {

            throw new IllegalStateException(
                    "PayFast process URL does not match the configured environment."
            );
        }

        if (!expectedValidateUrl.equals(validateUrl)) {

            throw new IllegalStateException(
                    "PayFast validation URL does not match the configured environment."
            );
        }
    }

    /*
     * =====================================================
     * CALLBACK URL VALIDATION
     * =====================================================
     *
     * Production:
     * HTTPS required.
     *
     * Sandbox:
     * HTTP or HTTPS permitted for development.
     *
     * Reject malformed URLs and URLs containing
     * credentials or fragments.
     */

    private void validateCallbackUrl(
            String value,
            String description
    ) {

        final URI uri;

        try {

            uri = URI.create(value);

        } catch (IllegalArgumentException exception) {

            throw new IllegalStateException(
                    description + " is invalid.",
                    exception
            );
        }

        if (!uri.isAbsolute()
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawFragment() != null) {

            throw new IllegalStateException(
                    description
                            + " must be an absolute HTTP(S) URL without credentials or a fragment."
            );
        }

        String scheme =
                uri.getScheme();

        boolean https =
                "https".equalsIgnoreCase(scheme);

        boolean http =
                "http".equalsIgnoreCase(scheme);

        /*
         * Sandbox permits local HTTP testing.
         */
        if (sandbox) {

            if (!https && !http) {

                throw new IllegalStateException(
                        description
                                + " must use HTTP or HTTPS."
                );
            }

            return;
        }

        /*
         * Live transactions require HTTPS.
         */
        if (!https) {

            throw new IllegalStateException(
                    description
                            + " must use HTTPS in production."
            );
        }
    }
}