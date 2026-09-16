package com.shopco.auth.application;

import com.shopco.auth.api.LoginRequest;
import com.shopco.auth.api.LoginResponse;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.TokenService;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthenticationService {

    private final AuthenticationManager
            authenticationManager;

    private final TokenService tokenService;

    private final RefreshTokenService
            refreshTokenService;

    private final UserRepository
            userRepository;

    public AuthenticationService(
            AuthenticationManager authenticationManager,
            TokenService tokenService,
            RefreshTokenService refreshTokenService,
            UserRepository userRepository
    ) {
        this.authenticationManager =
                authenticationManager;

        this.tokenService =
                tokenService;

        this.refreshTokenService =
                refreshTokenService;

        this.userRepository =
                userRepository;
    }

    public LoginResult login(
            LoginRequest request
    ) {

        String email =
                request.email()
                        .trim()
                        .toLowerCase(Locale.ROOT);

        Authentication authentication =
                authenticationManager.authenticate(
                        UsernamePasswordAuthenticationToken
                                .unauthenticated(
                                        email,
                                        request.password()
                                )
                );

        User user =
                userRepository
                        .findByEmailIgnoreCase(email)
                        .orElseThrow();

        String accessToken =
                tokenService.generateAccessToken(
                        authentication
                );

        var refreshToken =
                refreshTokenService.issue(
                        user
                );

        LoginResponse response =
                new LoginResponse(
                        accessToken,
                        "Bearer",
                        tokenService
                                .getExpiresInSeconds()
                );

        return new LoginResult(
                response,
                refreshToken.rawToken()
        );
    }

    public record LoginResult(
            LoginResponse response,
            String refreshToken
    ) {
    }
}