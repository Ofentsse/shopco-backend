package com.shopco.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

import javax.crypto.SecretKey;

import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtConfigTest {

    private static final String ISSUER =
            "shopco-api";

    private JwtConfig jwtConfig;

    private SecretKey secretKey;

    private JwtEncoder jwtEncoder;

    @BeforeEach
    void setUp() {

        jwtConfig =
                new JwtConfig();

        byte[] secretBytes =
                new byte[32];

        Arrays.fill(
                secretBytes,
                (byte) 7
        );

        String encodedSecret =
                Base64
                        .getEncoder()
                        .encodeToString(
                                secretBytes
                        );

        secretKey =
                jwtConfig.jwtSecretKey(
                        encodedSecret
                );

        jwtEncoder =
                jwtConfig.jwtEncoder(
                        secretKey
                );
    }

    /*
     * =========================================================
     * SECRET VALIDATION
     * =========================================================
     */

    @Test
    void jwtSecretKeyShouldAcceptValidBase64Hs256Secret() {

        byte[] expected =
                new byte[32];

        Arrays.fill(
                expected,
                (byte) 11
        );

        String encoded =
                Base64
                        .getEncoder()
                        .encodeToString(
                                expected
                        );

        SecretKey key =
                jwtConfig.jwtSecretKey(
                        encoded
                );

        assertNotNull(
                key
        );

        assertArrayEquals(
                expected,
                key.getEncoded()
        );

        assertEquals(
                "HmacSHA256",
                key.getAlgorithm()
        );
    }

    @Test
    void jwtSecretKeyShouldRejectBlankSecret() {

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                jwtConfig.jwtSecretKey(
                                        "   "
                                )
                );

        assertEquals(
                "JWT secret must be configured.",
                exception.getMessage()
        );
    }

    @Test
    void jwtSecretKeyShouldRejectInvalidBase64() {

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                jwtConfig.jwtSecretKey(
                                        "%%%not-base64%%%"
                                )
                );

        assertEquals(
                "JWT secret must be valid Base64.",
                exception.getMessage()
        );
    }

    @Test
    void jwtSecretKeyShouldRejectSecretShorterThan32Bytes() {

        byte[] shortSecret =
                new byte[16];

        String encoded =
                Base64
                        .getEncoder()
                        .encodeToString(
                                shortSecret
                        );

        IllegalStateException exception =
                assertThrows(
                        IllegalStateException.class,
                        () ->
                                jwtConfig.jwtSecretKey(
                                        encoded
                                )
                );

        assertEquals(
                "JWT secret must decode to at least 32 bytes for HS256.",
                exception.getMessage()
        );
    }

    /*
     * =========================================================
     * ROLE CONVERSION
     * =========================================================
     */

    @Test
    void jwtAuthenticationConverterShouldPreserveRolePrefix() {

        Instant now =
                Instant.now();

        Jwt jwt =
                Jwt.withTokenValue(
                                "token"
                        )
                        .header(
                                "alg",
                                "HS256"
                        )
                        .claim(
                                "sub",
                                "customer@example.com"
                        )
                        .claim(
                                "roles",
                                List.of(
                                        "ROLE_CUSTOMER"
                                )
                        )
                        .issuedAt(
                                now
                        )
                        .expiresAt(
                                now.plusSeconds(
                                        900
                                )
                        )
                        .build();

        JwtAuthenticationConverter converter =
                jwtConfig
                        .jwtAuthenticationConverter();

        Authentication authentication =
                converter.convert(
                        jwt
                );

        assertNotNull(
                authentication
        );

        assertEquals(
                "customer@example.com",
                authentication.getName()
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

        /*
         * Important:
         *
         * must NOT become
         * ROLE_ROLE_CUSTOMER.
         */
        assertTrue(
                authentication
                        .getAuthorities()
                        .stream()
                        .noneMatch(authority ->
                                authority
                                        .getAuthority()
                                        .equals(
                                                "ROLE_ROLE_CUSTOMER"
                                        )
                        )
        );
    }

    /*
     * =========================================================
     * ISSUER VALIDATION
     * =========================================================
     */

    @Test
    void jwtDecoderShouldAcceptCorrectIssuer() {

        JwtDecoder decoder =
                jwtConfig.jwtDecoder(
                        secretKey,
                        ISSUER
                );

        String token =
                createToken(
                        ISSUER,
                        Instant.now(),
                        Instant.now()
                                .plusSeconds(900)
                );

        Jwt decoded =
                decoder.decode(
                        token
                );

        assertEquals(
                ISSUER,
                decoded.getClaimAsString(
                        "iss"
                )
        );

        assertEquals(
                "customer@example.com",
                decoded.getSubject()
        );
    }

    @Test
    void jwtDecoderShouldRejectWrongIssuer() {

        JwtDecoder decoder =
                jwtConfig.jwtDecoder(
                        secretKey,
                        ISSUER
                );

        String token =
                createToken(
                        "evil-issuer",
                        Instant.now(),
                        Instant.now()
                                .plusSeconds(900)
                );

        assertThrows(
                JwtException.class,
                () ->
                        decoder.decode(
                                token
                        )
        );
    }

    /*
     * =========================================================
     * EXPIRATION
     * =========================================================
     */

    @Test
    void jwtDecoderShouldRejectExpiredToken() {

        JwtDecoder decoder =
                jwtConfig.jwtDecoder(
                        secretKey,
                        ISSUER
                );

        Instant now =
                Instant.now();

        String token =
                createToken(
                        ISSUER,
                        now.minusSeconds(120),
                        now.minusSeconds(60)
                );

        assertThrows(
                JwtException.class,
                () ->
                        decoder.decode(
                                token
                        )
        );
    }

    /*
     * =========================================================
     * MALFORMED JWT
     * =========================================================
     */

    @Test
    void jwtDecoderShouldRejectMalformedToken() {

        JwtDecoder decoder =
                jwtConfig.jwtDecoder(
                        secretKey,
                        ISSUER
                );

        assertThrows(
                JwtException.class,
                () ->
                        decoder.decode(
                                "this-is-not-a-jwt"
                        )
        );
    }

    /*
     * =========================================================
     * TEST TOKEN HELPER
     * =========================================================
     */

    private String createToken(
            String issuer,
            Instant issuedAt,
            Instant expiresAt
    ) {

        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuer(
                                issuer
                        )
                        .subject(
                                "customer@example.com"
                        )
                        .issuedAt(
                                issuedAt
                        )
                        .expiresAt(
                                expiresAt
                        )
                        .claim(
                                "roles",
                                List.of(
                                        "ROLE_CUSTOMER"
                                )
                        )
                        .build();

        return jwtEncoder
                .encode(
                        JwtEncoderParameters
                                .from(
                                        claims
                                )
                )
                .getTokenValue();
    }
}