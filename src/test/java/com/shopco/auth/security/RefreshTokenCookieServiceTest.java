package com.shopco.auth.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefreshTokenCookieServiceTest {

    private static final String COOKIE_NAME =
            "shopco_refresh";

    private static final long REFRESH_TOKEN_DAYS =
            30;

    /*
     * =========================================================
     * WRITE COOKIE
     * =========================================================
     */

    @Test
    void writeShouldCreateHttpOnlyRefreshCookie() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        false,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        cookieService.write(
                response,
                "refresh-token-value"
        );

        String setCookie =
                response.getHeader(
                        "Set-Cookie"
                );

        assertTrue(
                setCookie.contains(
                        "shopco_refresh=refresh-token-value"
                )
        );

        assertTrue(
                setCookie.contains(
                        "HttpOnly"
                )
        );

        assertTrue(
                setCookie.contains(
                        "SameSite=Lax"
                )
        );

        assertTrue(
                setCookie.contains(
                        "Path=/api/v1/auth"
                )
        );

        assertTrue(
                setCookie.contains(
                        "Max-Age="
                                + Duration
                                        .ofDays(
                                                REFRESH_TOKEN_DAYS
                                        )
                                        .getSeconds()
                )
        );

        /*
         * Local configuration:
         *
         * cookie-secure = false
         */
        assertFalse(
                setCookie.contains(
                        "Secure"
                )
        );
    }

    /*
     * =========================================================
     * PRODUCTION SECURE COOKIE
     * =========================================================
     */

    @Test
    void writeShouldMarkCookieSecureWhenConfigured() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        true,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        cookieService.write(
                response,
                "refresh-token-value"
        );

        String setCookie =
                response.getHeader(
                        "Set-Cookie"
                );

        assertTrue(
                setCookie.contains(
                        "Secure"
                )
        );

        assertTrue(
                setCookie.contains(
                        "HttpOnly"
                )
        );

        assertTrue(
                setCookie.contains(
                        "SameSite=Lax"
                )
        );
    }

    /*
     * =========================================================
     * CLEAR COOKIE
     * =========================================================
     */

    @Test
    void clearShouldExpireRefreshCookieImmediately() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        false,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        cookieService.clear(
                response
        );

        String setCookie =
                response.getHeader(
                        "Set-Cookie"
                );

        /*
         * Cookie value must be empty.
         */
        assertTrue(
                setCookie.contains(
                        "shopco_refresh="
                )
        );

        /*
         * Max-Age=0 instructs the browser
         * to remove the cookie immediately.
         */
        assertTrue(
                setCookie.contains(
                        "Max-Age=0"
                )
        );

        /*
         * The path must match the path used
         * when the cookie was created.
         *
         * Otherwise the browser may not
         * remove the original cookie.
         */
        assertTrue(
                setCookie.contains(
                        "Path=/api/v1/auth"
                )
        );

        assertTrue(
                setCookie.contains(
                        "HttpOnly"
                )
        );

        assertTrue(
                setCookie.contains(
                        "SameSite=Lax"
                )
        );
    }

    /*
     * =========================================================
     * READ COOKIE
     * =========================================================
     */

    @Test
    void readShouldReturnRefreshTokenWhenCookieExists() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        false,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setCookies(
                new Cookie(
                        "other_cookie",
                        "other-value"
                ),
                new Cookie(
                        COOKIE_NAME,
                        "refresh-token-value"
                )
        );

        Optional<String> result =
                cookieService.read(
                        request
                );

        assertTrue(
                result.isPresent()
        );

        assertEquals(
                "refresh-token-value",
                result.get()
        );
    }

    @Test
    void readShouldReturnEmptyWhenRefreshCookieIsMissing() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        false,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.setCookies(
                new Cookie(
                        "other_cookie",
                        "other-value"
                )
        );

        Optional<String> result =
                cookieService.read(
                        request
                );

        assertTrue(
                result.isEmpty()
        );
    }

    @Test
    void readShouldReturnEmptyWhenRequestHasNoCookies() {

        RefreshTokenCookieService cookieService =
                new RefreshTokenCookieService(
                        COOKIE_NAME,
                        false,
                        REFRESH_TOKEN_DAYS
                );

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        Optional<String> result =
                cookieService.read(
                        request
                );

        assertTrue(
                result.isEmpty()
        );
    }
}