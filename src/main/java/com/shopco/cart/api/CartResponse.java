package com.shopco.cart.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CartResponse(

        UUID cartId,

        List<CartItemResponse> items,

        int totalItems,

        BigDecimal subtotal,

        String currency

) {
}