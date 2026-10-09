package com.shopco.order.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(

        @NotBlank
        @Size(max = ValidationLimits.NAME_MAX)
        String firstName,

        @NotBlank
        @Size(max = ValidationLimits.NAME_MAX)
        String lastName,

        @NotBlank
        @Size(max = ValidationLimits.PHONE_MAX)
        String phone,

        @NotBlank
        @Size(max = ValidationLimits.ADDRESS_MAX)
        String addressLine1,

        @Size(max = ValidationLimits.ADDRESS_MAX)
        String addressLine2,

        @NotBlank
        @Size(max = ValidationLimits.CITY_MAX)
        String city,

        @NotBlank
        @Size(max = ValidationLimits.PROVINCE_MAX)
        String province,

        @NotBlank
        @Size(max = ValidationLimits.POSTAL_CODE_MAX)
        String postalCode,

        @NotBlank
        @Size(max = ValidationLimits.COUNTRY_MAX)
        String country,

        @Size(max = ValidationLimits.PROMOTION_CODE_MAX)
        String promotionCode

) {

    /*
     * Backwards-compatible constructor.
     *
     * Existing checkout tests and clients that
     * do not provide a promotion code can continue
     * using the original nine-field constructor.
     */
    public CheckoutRequest(
            String firstName,
            String lastName,
            String phone,
            String addressLine1,
            String addressLine2,
            String city,
            String province,
            String postalCode,
            String country
    ) {

        this(
                firstName,
                lastName,
                phone,
                addressLine1,
                addressLine2,
                city,
                province,
                postalCode,
                country,
                null
        );
    }
}