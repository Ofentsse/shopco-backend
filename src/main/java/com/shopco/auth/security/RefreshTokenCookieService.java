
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

    private static final String COOKIE_PATH =
            "/api/v1/auth";

    private static final String SAME_SITE_POLICY =
            "Lax";

    private final String cookieName;
    private final boolean secure;
    private final long refreshTokenDays;

    public RefreshTokenCookieService(
            @Value("${security.refresh-token.cookie-name}")
            String cookieName,

            @Value("${security.refresh-token.cookie-secure}")
            boolean secure,

            @Value("${security.refresh-token.days}")
            long refreshTokenDays
    ) {

        if (cookieName == null || cookieName.isBlank()) {
            throw new IllegalStateException(
                    "Refresh-token cookie name must be configured."
            );
        }

        if (refreshTokenDays <= 0) {
            throw new IllegalStateException(
                    "Refresh-token lifetime must be positive."
            );
        }

        this.cookieName = cookieName.trim();
        this.secure = secure;
        this.refreshTokenDays = refreshTokenDays;
    }

    /*
     * Write the refresh token as an HttpOnly cookie.
     *
     * Production must configure:
     * security.refresh-token.cookie-secure=true
     */
    public void write(
            HttpServletResponse response,
            String token
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(cookieName, token)
                        .httpOnly(true)
                        .secure(secure)
                        .sameSite(SAME_SITE_POLICY)
                        .path(COOKIE_PATH)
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

    /*
     * Clear the refresh-token cookie.
     *
     * Use the same cookie name, path
     * and security attributes as write().
     */
    public void clear(
            HttpServletResponse response
    ) {

        ResponseCookie cookie =
                ResponseCookie
                        .from(cookieName, "")
                        .httpOnly(true)
                        .secure(secure)
                        .sameSite(SAME_SITE_POLICY)
                        .path(COOKIE_PATH)
                        .maxAge(Duration.ZERO)
                        .build();

        response.addHeader(
                "Set-Cookie",
                cookie.toString()
        );
    }

    /*
     * Read the refresh token from
     * the incoming request cookies.
     */
    public Optional<String> read(
            HttpServletRequest request
    ) {

        Cookie[] cookies = request.getCookies();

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
