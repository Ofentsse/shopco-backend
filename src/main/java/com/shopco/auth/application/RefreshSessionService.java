
package com.shopco.auth.application;

import com.shopco.auth.api.LoginResponse;
import com.shopco.auth.security.RefreshTokenService;
import com.shopco.auth.security.TokenService;
import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.shared.exception.InvalidRefreshTokenException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class RefreshSessionService {

    private final RefreshTokenService refreshTokenService;
    private final ShopcoUserDetailsService userDetailsService;
    private final TokenService tokenService;

    public RefreshSessionService(
            RefreshTokenService refreshTokenService,
            ShopcoUserDetailsService userDetailsService,
            TokenService tokenService
    ) {
        this.refreshTokenService = refreshTokenService;
        this.userDetailsService = userDetailsService;
        this.tokenService = tokenService;
    }

    /*
     * Rotate a refresh token and issue a new
     * JWT access token.
     *
     * SECURITY:
     * A disabled, locked or expired account
     * must not receive a new access token.
     */
    public RefreshResult refresh(
            String rawRefreshToken
    ) {

        var rotated =
                refreshTokenService.rotate(rawRefreshToken);

        UserDetails userDetails;

        try {

            userDetails =
                    userDetailsService.loadUserByUsername(
                            rotated.user().getEmail()
                    );

        } catch (UsernameNotFoundException exception) {

            /*
             * The refresh token has already rotated.
             * Revoke the replacement token family so
             * an orphaned session cannot remain active.
             */
            refreshTokenService.revokeFamily(
                    rotated.rawToken()
            );

            throw new InvalidRefreshTokenException();
        }

        /*
         * Check account state before creating
         * an authenticated principal.
         */
        if (!userDetails.isEnabled()
                || !userDetails.isAccountNonLocked()
                || !userDetails.isAccountNonExpired()
                || !userDetails.isCredentialsNonExpired()) {

            /*
             * Reject the session and invalidate
             * the entire refresh-token family.
             */
            refreshTokenService.revokeFamily(
                    rotated.rawToken()
            );

            throw new InvalidRefreshTokenException();
        }

        /*
         * Account is eligible for authentication.
         */
        var authentication =
                UsernamePasswordAuthenticationToken
                        .authenticated(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );

        String accessToken =
                tokenService.generateAccessToken(
                        authentication
                );

        LoginResponse response =
                new LoginResponse(
                        accessToken,
                        "Bearer",
                        tokenService.getExpiresInSeconds()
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
