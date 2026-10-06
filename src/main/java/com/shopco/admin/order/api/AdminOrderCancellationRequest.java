package com.shopco.admin.order.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminOrderCancellationRequest(

        @NotBlank
        @Size(max = 500)
        String reason

) {
}