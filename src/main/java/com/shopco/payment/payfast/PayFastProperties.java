package com.shopco.payment.payfast;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PayFastProperties {

    private final boolean sandbox;

    private final String processUrl;
    private final String validateUrl;

    private final String returnUrl;
    private final String cancelUrl;
    private final String notifyUrl;

    private final String merchantId;
    private final String merchantKey;
    private final String passphrase;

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
            String passphrase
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
    }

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

    public void validateConfiguration() {

        if (merchantId == null
                || merchantId.isBlank()) {

            throw new IllegalStateException(
                    "PayFast merchant ID is not configured."
            );
        }

        if (merchantKey == null
                || merchantKey.isBlank()) {

            throw new IllegalStateException(
                    "PayFast merchant key is not configured."
            );
        }
    }
}