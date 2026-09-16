package com.shopco.auth.application;

import com.shopco.auth.api.LoginResponse;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.TokenService;
import com.shopco.auth.security.ShopcoUserDetailsService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class RefreshSessionService {

    private final RefreshTokenService
            refreshTokenService;

    private final ShopcoUserDetailsService
            userDetailsService;

    private final TokenService tokenService;

    public RefreshSessionService(
            RefreshTokenService refreshTokenService,
            ShopcoUserDetailsService userDetailsService,
            TokenService tokenService
    ) {
        this.refreshTokenService =
                refreshTokenService;

        this.userDetailsService =
                userDetailsService;

        this.tokenService =
                tokenService;
    }

    public RefreshResult refresh(
            String rawRefreshToken
    ) {

        var rotated =
                refreshTokenService.rotate(
                        rawRefreshToken
                );

        UserDetails userDetails =
                userDetailsService
                        .loadUserByUsername(
                                rotated
                                        .user()
                                        .getEmail()
                        );

        var authentication =
                UsernamePasswordAuthenticationToken
                        .authenticated(
                                userDetails,
                                null,
                                userDetails
                                        .getAuthorities()
                        );

        String accessToken =
                tokenService
                        .generateAccessToken(
                                authentication
                        );

        LoginResponse response =
                new LoginResponse(
                        accessToken,
                        "Bearer",
                        tokenService
                                .getExpiresInSeconds()
                );

        return new RefreshResult(
                response,
                rotated.rawToken()
        );
    }

    public record RefreshResult(
            LoginResponse response,
            String refreshToken
    ) {
    }
}