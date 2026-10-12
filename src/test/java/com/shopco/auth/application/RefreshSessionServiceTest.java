package com.shopco.auth.application;

import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.auth.security.TokenService;
import com.shopco.shared.exception.InvalidRefreshTokenException;
import com.shopco.user.domain.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshSessionServiceTest {

    @Mock
    private RefreshTokenService
            refreshTokenService;

    @Mock
    private ShopcoUserDetailsService
            userDetailsService;

    @Mock
    private TokenService tokenService;

    @Mock
    private User user;

    private RefreshSessionService
            refreshSessionService;

    @BeforeEach
    void setUp() {

        refreshSessionService =
                new RefreshSessionService(
                        refreshTokenService,
                        userDetailsService,
                        tokenService
                );
    }

    /*
     * =========================================================
     * SUCCESSFUL REFRESH
     * =========================================================
     */

    @Test
    void refreshShouldRotateRefreshTokenAndIssueNewAccessToken() {

        String oldRefreshToken =
                "old-refresh-token";

        String replacementRefreshToken =
                "replacement-refresh-token";

        String email =
                "customer@example.com";

        when(
                user.getEmail()
        ).thenReturn(
                email
        );

        RefreshTokenService.IssuedRefreshToken
                rotatedToken =
                new RefreshTokenService
                        .IssuedRefreshToken(
                                replacementRefreshToken,
                                user,
                                Instant.now()
                                        .plusSeconds(
                                                2_592_000
                                        )
                        );

        when(
                refreshTokenService.rotate(
                        oldRefreshToken
                )
        ).thenReturn(
                rotatedToken
        );

        UserDetails userDetails =
                org.springframework.security
                        .core.userdetails.User
                        .withUsername(
                                email
                        )
                        .password(
                                "not-used"
                        )
                        .authorities(
                                "ROLE_CUSTOMER"
                        )
                        .build();

        when(
                userDetailsService
                        .loadUserByUsername(
                                email
                        )
        ).thenReturn(
                userDetails
        );

        when(
                tokenService
                        .generateAccessToken(
                                any(Authentication.class)
                        )
        ).thenReturn(
                "new-access-token"
        );

        when(
                tokenService
                        .getExpiresInSeconds()
        ).thenReturn(
                900L
        );

        RefreshSessionService.RefreshResult
                result =
                refreshSessionService.refresh(
                        oldRefreshToken
                );

        assertNotNull(
                result
        );

        /*
         * New access token.
         */
        assertEquals(
                "new-access-token",
                result.response()
                        .accessToken()
        );

        assertEquals(
                "Bearer",
                result.response()
                        .tokenType()
        );

        assertEquals(
                900L,
                result.response()
                        .expiresIn()
        );

        /*
         * The replacement refresh token must
         * be returned to the controller.
         */
        assertEquals(
                replacementRefreshToken,
                result.refreshToken()
        );

        /*
         * It must not return the old refresh
         * token again.
         */
        assertFalse(
                oldRefreshToken.equals(
                        result.refreshToken()
                )
        );

        verify(
                refreshTokenService
        ).rotate(
                oldRefreshToken
        );

        verify(
                userDetailsService
        ).loadUserByUsername(
                email
        );

        verify(
                tokenService
        ).getExpiresInSeconds();
    }

    /*
     * =========================================================
     * AUTHENTICATION USED FOR NEW JWT
     * =========================================================
     */

    @Test
    void refreshShouldGenerateAccessTokenUsingRotatedTokenUser() {

        String rawRefreshToken =
                "valid-refresh-token";

        String email =
                "customer@example.com";

        when(
                user.getEmail()
        ).thenReturn(
                email
        );

        RefreshTokenService.IssuedRefreshToken
                rotatedToken =
                new RefreshTokenService
                        .IssuedRefreshToken(
                                "new-refresh-token",
                                user,
                                Instant.now()
                                        .plusSeconds(
                                                2_592_000
                                        )
                        );

        when(
                refreshTokenService.rotate(
                        rawRefreshToken
                )
        ).thenReturn(
                rotatedToken
        );

        UserDetails userDetails =
                org.springframework.security
                        .core.userdetails.User
                        .withUsername(
                                email
                        )
                        .password(
                                "not-used"
                        )
                        .authorities(
                                "ROLE_CUSTOMER"
                        )
                        .build();

        when(
                userDetailsService
                        .loadUserByUsername(
                                email
                        )
        ).thenReturn(
                userDetails
        );

        when(
                tokenService
                        .generateAccessToken(
                                any(Authentication.class)
                        )
        ).thenReturn(
                "access-token"
        );

        when(
                tokenService
                        .getExpiresInSeconds()
        ).thenReturn(
                900L
        );

        refreshSessionService.refresh(
                rawRefreshToken
        );

        ArgumentCaptor<Authentication>
                authenticationCaptor =
                ArgumentCaptor.forClass(
                        Authentication.class
                );

        verify(
                tokenService
        ).generateAccessToken(
                authenticationCaptor.capture()
        );

        Authentication authentication =
                authenticationCaptor.getValue();

        assertNotNull(
                authentication
        );

        /*
         * Refresh-created Authentication must
         * already be authenticated because the
         * refresh token has been validated and
         * the user was loaded from persistence.
         */
        assertTrue(
                authentication.isAuthenticated()
        );

        assertEquals(
                email,
                authentication.getName()
        );

        /*
         * Refresh authentication does not need
         * the user's password.
         */
        assertNull(
                authentication.getCredentials()
        );

        assertTrue(
                authentication
                        .getAuthorities()
                        .stream()
                        .anyMatch(authority ->
                                authority
                                        .getAuthority()
                                        .equals(
                                                "ROLE_CUSTOMER"
                                        )
                        )
        );
    }

    /*
     * =========================================================
     * ROTATION FAILURE
     * =========================================================
     */

    @Test
    void refreshShouldRejectInvalidRefreshToken() {

        String invalidRefreshToken =
                "invalid-refresh-token";

        when(
                refreshTokenService.rotate(
                        invalidRefreshToken
                )
        ).thenThrow(
                new InvalidRefreshTokenException()
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshSessionService
                                .refresh(
                                        invalidRefreshToken
                                )
        );

        /*
         * Once refresh-token rotation fails,
         * absolutely no new authentication
         * session should be created.
         */
        verifyNoInteractions(
                userDetailsService
        );

        verifyNoInteractions(
                tokenService
        );
    }

    /*
     * =========================================================
     * REUSED / REVOKED TOKEN
     * =========================================================
     */

    @Test
    void refreshShouldNotIssueAccessTokenWhenReusedTokenIsRejected() {

        String reusedRefreshToken =
                "previously-used-refresh-token";

        /*
         * RefreshTokenService performs the actual
         * reuse detection and family revocation.
         *
         * At this layer we verify that the
         * resulting security exception stops the
         * session workflow immediately.
         */
        when(
                refreshTokenService.rotate(
                        reusedRefreshToken
                )
        ).thenThrow(
                new InvalidRefreshTokenException()
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshSessionService
                                .refresh(
                                        reusedRefreshToken
                                )
        );

        verify(
                userDetailsService,
                never()
        ).loadUserByUsername(
                any()
        );

        verify(
                tokenService,
                never()
        ).generateAccessToken(
                any()
        );
    }

    /*
     * =========================================================
     * EXPIRED TOKEN
     * =========================================================
     */

    @Test
    void refreshShouldNotIssueAccessTokenWhenExpiredTokenIsRejected() {

        String expiredRefreshToken =
                "expired-refresh-token";

        when(
                refreshTokenService.rotate(
                        expiredRefreshToken
                )
        ).thenThrow(
                new InvalidRefreshTokenException()
        );

        assertThrows(
                InvalidRefreshTokenException.class,
                () ->
                        refreshSessionService
                                .refresh(
                                        expiredRefreshToken
                                )
        );

        verify(
                userDetailsService,
                never()
        ).loadUserByUsername(
                any()
        );

        verify(
                tokenService,
                never()
        ).generateAccessToken(
                any()
        );

        verify(
                tokenService,
                never()
        ).getExpiresInSeconds();
    }
}