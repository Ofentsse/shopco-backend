package com.shopco.auth.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

@Service
public class RefreshTokenCookieService {

    private final String cookieName;
    private final boolean secure;
    private final long refreshTokenDays;

    public RefreshTokenCookieService(

            @Value(
                "${security.refresh-token.cookie-name}"
            )
            String cookieName,

            @Value(
                "${security.refresh-token.cookie-secure}"
            )
            boolean secure,

            @Value(
                "${security.refresh-token.days}"
            )
            long refreshTokenDays
    ) {
        this.cookieName = cookieName;
        this.secure = secure;
        this.refreshTokenDays =
                refreshTokenDays;
    }

    public void write(
            HttpServletResponse response,
            String token
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                cookieName,
                                token
                        )
                        .httpOnly(true)
                        .secure(secure)
                        .sameSite("Lax")
                        .path("/api/v1/auth")
                        .maxAge(
                                Duration.ofDays(
                                        refreshTokenDays
                                )
                        )
                        .build();

        response.addHeader(
                "Set-Cookie",
                cookie.toString()
        );
    }

    public void clear(
            HttpServletResponse response
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(
                                cookieName,
                                ""
                        )
                        .httpOnly(true)
                        .secure(secure)
                        .sameSite("Lax")
                        .path("/api/v1/auth")
                        .maxAge(Duration.ZERO)
                        .build();

        response.addHeader(
                "Set-Cookie",
                cookie.toString()
        );
    }

    public Optional<String> read(
            HttpServletRequest request
    ) {

        Cookie[] cookies =
                request.getCookies();

        if (cookies == null) {
            return Optional.empty();
        }

        return Arrays
                .stream(cookies)
                .filter(cookie ->
                        cookieName.equals(
                                cookie.getName()
                        )
                )
                .map(Cookie::getValue)
                .findFirst();
    }
}