package com.shopco.order.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentFailureRequest(

        @NotBlank
        @Size(max = 50)
        String provider,

        @NotBlank
        @Size(max = 150)
        String eventId

) {
}