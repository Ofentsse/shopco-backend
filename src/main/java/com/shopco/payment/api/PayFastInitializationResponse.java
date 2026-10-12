package com.shopco.payment.api;

import java.util.Map;

public record PayFastInitializationResponse(

        String provider,

        String paymentUrl,

        Map<String, String> fields

) {
}