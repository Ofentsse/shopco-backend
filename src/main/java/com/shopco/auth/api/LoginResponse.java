package com.shopco.auth.api;

public record LoginResponse(

        String accessToken,
        String tokenType,
        long expiresIn

) {
}