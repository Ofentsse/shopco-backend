package com.shopco.auth.api;

import com.shopco.auth.application.AuthenticationService;
import com.shopco.auth.application.RefreshSessionService;
import com.shopco.auth.application.RegistrationService;
import com.shopco.auth.security.RefreshTokenCookieService;
import com.shopco.auth.security.RefreshTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerLogoutTest {

    @Mock
    private RegistrationService registrationService;

    @Mock
    private AuthenticationService authenticationService;

    @Mock
    private RefreshSessionService refreshSessionService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private RefreshTokenCookieService cookieService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    private AuthController authController;

    @BeforeEach
    void setUp() {

        authController =
                new AuthController(
                        registrationService,
                        authenticationService,
                        refreshSessionService,
                        refreshTokenService,
                        cookieService
                );
    }

    /*
     * =========================================================
     * LOGOUT WITH REFRESH TOKEN
     * =========================================================
     */

    @Test
    void logoutShouldRevokeRefreshTokenFamilyAndClearCookie() {

        String refreshToken =
                "active-refresh-token";

        when(
                cookieService.read(
                        request
                )
        ).thenReturn(
                Optional.of(
                        refreshToken
                )
        );

        ResponseEntity<Void> result =
                authController.logout(
                        request,
                        response
                );

        /*
         * The entire refresh-token family
         * must be revoked.
         */
        verify(
                refreshTokenService
        ).revokeFamily(
                refreshToken
        );

        /*
         * Browser refresh cookie must always
         * be cleared during logout.
         */
        verify(
                cookieService
        ).clear(
                response
        );

        assertEquals(
                HttpStatus.NO_CONTENT,
                result.getStatusCode()
        );

        assertNull(
                result.getBody()
        );
    }

    /*
     * =========================================================
     * LOGOUT WITHOUT REFRESH TOKEN
     * =========================================================
     */

    @Test
    void logoutShouldStillSucceedWhenRefreshCookieIsMissing() {

        when(
                cookieService.read(
                        request
                )
        ).thenReturn(
                Optional.empty()
        );

        ResponseEntity<Void> result =
                authController.logout(
                        request,
                        response
                );

        /*
         * There is no token to revoke.
         */
        verify(
                refreshTokenService,
                never()
        ).revokeFamily(
                org.mockito.ArgumentMatchers
                        .anyString()
        );

        /*
         * Clear cookie anyway.
         *
         * Logout should leave the browser
         * in a clean state even if the
         * cookie was already absent.
         */
        verify(
                cookieService
        ).clear(
                response
        );

        assertEquals(
                HttpStatus.NO_CONTENT,
                result.getStatusCode()
        );

        assertNull(
                result.getBody()
        );
    }

    /*
     * =========================================================
     * COOKIE READ VERIFICATION
     * =========================================================
     */

    @Test
    void logoutShouldReadRefreshTokenFromRequest() {

        when(
                cookieService.read(
                        request
                )
        ).thenReturn(
                Optional.empty()
        );

        authController.logout(
                request,
                response
        );

        verify(
                cookieService
        ).read(
                request
        );

        verify(
                cookieService
        ).clear(
                response
        );
    }
}