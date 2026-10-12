package com.shopco.auth.application;

import com.shopco.auth.api.LoginRequest;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.TokenService;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private AuthenticationManager
            authenticationManager;

    @Mock
    private TokenService tokenService;

    @Mock
    private RefreshTokenService
            refreshTokenService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    @Mock
    private User user;

    private AuthenticationService
            authenticationService;

    @BeforeEach
    void setUp() {

        authenticationService =
                new AuthenticationService(
                        authenticationManager,
                        tokenService,
                        refreshTokenService,
                        userRepository
                );
    }

    @Test
    void loginShouldNormalizeEmailAndReturnTokens() {

        LoginRequest request =
                new LoginRequest(
                        "  Customer@Example.COM  ",
                        "SecurePassword123!"
                );

        when(
                authenticationManager.authenticate(
                        any(Authentication.class)
                )
        ).thenReturn(
                authentication
        );

        when(
                userRepository.findByEmailIgnoreCase(
                        "customer@example.com"
                )
        ).thenReturn(
                Optional.of(user)
        );

        when(
                tokenService.generateAccessToken(
                        authentication
                )
        ).thenReturn(
                "access-token"
        );

        when(
                tokenService.getExpiresInSeconds()
        ).thenReturn(
                900L
        );

        when(
                refreshTokenService.issue(user)
        ).thenReturn(
                new RefreshTokenService
                        .IssuedRefreshToken(
                                "refresh-token",
                                user,
                                Instant.now()
                                        .plusSeconds(3600)
                        )
        );

        AuthenticationService.LoginResult result =
                authenticationService.login(
                        request
                );

        assertNotNull(result);

        assertEquals(
                "access-token",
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

        assertEquals(
                "refresh-token",
                result.refreshToken()
        );

        /*
         * Verify what was actually sent to
         * AuthenticationManager.
         */
        ArgumentCaptor<Authentication>
                authenticationCaptor =
                ArgumentCaptor.forClass(
                        Authentication.class
                );

        verify(
                authenticationManager
        ).authenticate(
                authenticationCaptor.capture()
        );

        Authentication submitted =
                authenticationCaptor.getValue();

        assertEquals(
                "customer@example.com",
                submitted.getName()
        );

        assertEquals(
                "SecurePassword123!",
                submitted.getCredentials()
        );

        /*
         * Before AuthenticationManager processes
         * it, the authentication request must not
         * already be trusted.
         */
        assertFalse(
                submitted.isAuthenticated()
        );

        verify(
                userRepository
        ).findByEmailIgnoreCase(
                "customer@example.com"
        );

        verify(
                tokenService
        ).generateAccessToken(
                authentication
        );

        verify(
                refreshTokenService
        ).issue(user);
    }

    @Test
    void loginShouldRejectInvalidCredentials() {

        LoginRequest request =
                new LoginRequest(
                        "customer@example.com",
                        "WrongPassword123!"
                );

        when(
                authenticationManager.authenticate(
                        any(Authentication.class)
                )
        ).thenThrow(
                new BadCredentialsException(
                        "Bad credentials"
                )
        );

        assertThrows(
                BadCredentialsException.class,
                () ->
                        authenticationService.login(
                                request
                        )
        );

        /*
         * Authentication failed.
         *
         * Do not query the user again,
         * generate a JWT or issue a
         * refresh token.
         */
        verify(
                userRepository,
                never()
        ).findByEmailIgnoreCase(
                any()
        );

        verify(
                tokenService,
                never()
        ).generateAccessToken(
                any()
        );

        verify(
                refreshTokenService,
                never()
        ).issue(
                any()
        );
    }

    @Test
    void loginShouldNotIssueTokensWhenUserDisappearsAfterAuthentication() {

        LoginRequest request =
                new LoginRequest(
                        "customer@example.com",
                        "SecurePassword123!"
                );

        when(
                authenticationManager.authenticate(
                        any(Authentication.class)
                )
        ).thenReturn(
                authentication
        );

        when(
                userRepository.findByEmailIgnoreCase(
                        "customer@example.com"
                )
        ).thenReturn(
                Optional.empty()
        );

        assertThrows(
                RuntimeException.class,
                () ->
                        authenticationService.login(
                                request
                        )
        );

        verify(
                tokenService,
                never()
        ).generateAccessToken(
                any()
        );

        verify(
                refreshTokenService,
                never()
        ).issue(
                any()
        );
    }
}