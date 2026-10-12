package com.shopco.admin.order.api;

import java.math.BigDecimal;

public record AdminOrderItemResponse(

        String productName,

        String sku,

        String colour,

        String size,

        int quantity,

        BigDecimal unitPrice,

        BigDecimal lineTotal

) {
}