
package com.shopco.payment.payfast;

import com.shopco.shared.exception.InvalidPayFastNotificationException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayFastSourceIpValidatorSecurityTest {

    /*
     * =====================================================
     * MOCK CONFIGURATION
     * =====================================================
     */

    @Mock
    private PayFastProperties properties;

    /*
     * =====================================================
     * TEST 1: REJECT HOSTNAMES
     * =====================================================
     *
     * Incoming source addresses must be IP literals.
     *
     * The validator must not perform DNS resolution
     * on an untrusted incoming hostname.
     */

    @Test
    void enabledValidationShouldRejectHostname() {

        when(properties.isSourceIpValidationEnabled())
                .thenReturn(true);

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertThrows(
                InvalidPayFastNotificationException.class,
                () -> validator.validate(
                        "www.payfast.co.za"
                )
        );
    }

    /*
     * =====================================================
     * TEST 2: REJECT INVALID IP ADDRESSES
     * =====================================================
     */

    @Test
    void enabledValidationShouldRejectInvalidIp() {

        when(properties.isSourceIpValidationEnabled())
                .thenReturn(true);

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertThrows(
                InvalidPayFastNotificationException.class,
                () -> validator.validate(
                        "203.0.113.999"
                )
        );
    }

    /*
     * =====================================================
     * TEST 3: REJECT MISSING IP ADDRESS
     * =====================================================
     */

    @Test
    void enabledValidationShouldRejectMissingIp() {

        when(properties.isSourceIpValidationEnabled())
                .thenReturn(true);

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertThrows(
                InvalidPayFastNotificationException.class,
                () -> validator.validate(null)
        );
    }

    /*
     * =====================================================
     * TEST 4: REJECT BLANK IP ADDRESS
     * =====================================================
     */

    @Test
    void enabledValidationShouldRejectBlankIp() {

        when(properties.isSourceIpValidationEnabled())
                .thenReturn(true);

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertThrows(
                InvalidPayFastNotificationException.class,
                () -> validator.validate("   ")
        );
    }

    /*
     * =====================================================
     * TEST 5: REJECT HEADER-LIKE ADDRESS
     * =====================================================
     *
     * Reject an untrusted value containing
     * multiple addresses.
     */

    @Test
    void enabledValidationShouldRejectCommaSeparatedIps() {

        when(properties.isSourceIpValidationEnabled())
                .thenReturn(true);

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertThrows(
                InvalidPayFastNotificationException.class,
                () -> validator.validate(
                        "203.0.113.10, 198.51.100.20"
                )
        );
    }

    /*
     * =====================================================
     * TEST 6: DISABLED VALIDATION
     * =====================================================
     *
     * Preserve existing behavior when source-IP
     * validation is explicitly disabled.
     *
     * This is not a recommended production setting.
     */

    @Test
    void disabledValidationShouldPreserveExistingBehavior() {

        PayFastSourceIpValidator validator =
                new PayFastSourceIpValidator(properties);

        assertDoesNotThrow(
                () -> validator.validate(null)
        );
    }
}
