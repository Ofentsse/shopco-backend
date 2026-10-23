
package com.shopco.auth.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class TokenService {

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final long accessTokenMinutes;

    public TokenService(
            JwtEncoder jwtEncoder,

            @Value("${security.jwt.issuer}")
            String issuer,

            @Value("${security.jwt.access-token-minutes}")
            long accessTokenMinutes
    ) {

        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException(
                    "JWT issuer must be configured."
            );
        }

        if (accessTokenMinutes <= 0) {
            throw new IllegalStateException(
                    "JWT access token lifetime must be positive."
            );
        }

        // Use the same normalized issuer as JwtConfig.
        this.issuer = issuer.trim();

        this.jwtEncoder = jwtEncoder;

        this.accessTokenMinutes = accessTokenMinutes;
    }

    /*
     * Generate a signed JWT access token
     * for an authenticated Shopco user.
     */
    public String generateAccessToken(
            Authentication authentication
    ) {

        Instant now = Instant.now();

        Instant expiresAt =
                now.plus(
                        Duration.ofMinutes(
                                accessTokenMinutes
                        )
                );

        List<String> roles =
                authentication
                        .getAuthorities()
                        .stream()
                        .map(authority ->
                                authority.getAuthority()
                        )
                        .toList();

        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(issuer)
                        .subject(authentication.getName())
                        .issuedAt(now)
                        .expiresAt(expiresAt)
                        .claim("roles", roles)
                        .build();

        return jwtEncoder
                .encode(
                        JwtEncoderParameters.from(
                                claims
                        )
                )
                .getTokenValue();
    }

    /*
     * Return the configured access-token
     * lifetime in seconds.
     */
    public long getExpiresInSeconds() {

        return Duration
                .ofMinutes(accessTokenMinutes)
                .toSeconds();
    }
}
