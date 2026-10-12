package com.shopco.order.api;

import com.shopco.shared.validation.ValidationLimits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentFailureRequest(

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PAYMENT_PROVIDER_MAX
        )
        String provider,

        @NotBlank
        @Size(
                max =
                        ValidationLimits
                                .PAYMENT_EVENT_ID_MAX
        )
        String eventId

) {
}