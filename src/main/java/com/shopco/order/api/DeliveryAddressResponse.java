package com.shopco.order.api;

public record DeliveryAddressResponse(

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
}