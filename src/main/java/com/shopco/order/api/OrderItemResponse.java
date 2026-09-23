package com.shopco.order.api;

import java.math.BigDecimal;

public record OrderItemResponse(

        String productName,
        String sku,
        String colour,
        String size,

        int quantity,

        BigDecimal unitPrice,
        BigDecimal lineTotal

) {
}