package com.shopco.auth.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenServiceTest {

    private static final String ISSUER =
            "shopco-api";

    private static final long ACCESS_TOKEN_MINUTES =
            15;

    @Mock
    private JwtEncoder jwtEncoder;

    @Mock
    private Jwt encodedJwt;

    private TokenService tokenService;

    @BeforeEach
    void setUp() {

        tokenService =
                new TokenService(
                        jwtEncoder,
                        ISSUER,
                        ACCESS_TOKEN_MINUTES
                );
    }

    @Test
    void generateAccessTokenShouldCreateExpectedClaims() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "customer@example.com",
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_CUSTOMER"
                                )
                        )
                );

        when(
                jwtEncoder.encode(
                        any(JwtEncoderParameters.class)
                )
        ).thenReturn(
                encodedJwt
        );

        when(
                encodedJwt.getTokenValue()
        ).thenReturn(
                "signed-jwt-token"
        );

        String token =
                tokenService.generateAccessToken(
                        authentication
                );

        assertEquals(
                "signed-jwt-token",
                token
        );

        ArgumentCaptor<JwtEncoderParameters>
                parametersCaptor =
                ArgumentCaptor.forClass(
                        JwtEncoderParameters.class
                );

        verify(
                jwtEncoder
        ).encode(
                parametersCaptor.capture()
        );

        JwtClaimsSet claims =
                parametersCaptor
                        .getValue()
                        .getClaims();

        assertEquals(
                ISSUER,
                claims.getClaimAsString(
                        "iss"
                )
        );

        assertEquals(
                "customer@example.com",
                claims.getSubject()
        );

        assertNotNull(
                claims.getIssuedAt()
        );

        assertNotNull(
                claims.getExpiresAt()
        );

        assertEquals(
                ACCESS_TOKEN_MINUTES * 60,
                Duration.between(
                                claims.getIssuedAt(),
                                claims.getExpiresAt()
                        )
                        .toSeconds()
        );

        assertEquals(
                List.of(
                        "ROLE_CUSTOMER"
                ),
                claims.getClaimAsStringList(
                        "roles"
                )
        );
    }

    @Test
    void generateAccessTokenShouldIncludeAllAuthorities() {

        Authentication authentication =
                new UsernamePasswordAuthenticationToken(
                        "admin@example.com",
                        null,
                        List.of(
                                new SimpleGrantedAuthority(
                                        "ROLE_CUSTOMER"
                                ),
                                new SimpleGrantedAuthority(
                                        "ROLE_ADMIN"
                                )
                        )
                );

        when(
                jwtEncoder.encode(
                        any(JwtEncoderParameters.class)
                )
        ).thenReturn(
                encodedJwt
        );

        when(
                encodedJwt.getTokenValue()
        ).thenReturn(
                "admin-token"
        );

        tokenService.generateAccessToken(
                authentication
        );

        ArgumentCaptor<JwtEncoderParameters>
                parametersCaptor =
                ArgumentCaptor.forClass(
                        JwtEncoderParameters.class
                );

        verify(
                jwtEncoder
        ).encode(
                parametersCaptor.capture()
        );

        JwtClaimsSet claims =
                parametersCaptor
                        .getValue()
                        .getClaims();

        List<String> roles =
                claims.getClaimAsStringList(
                        "roles"
                );

        assertEquals(
                2,
                roles.size()
        );

        assertEquals(
                true,
                roles.contains(
                        "ROLE_CUSTOMER"
                )
        );

        assertEquals(
                true,
                roles.contains(
                        "ROLE_ADMIN"
                )
        );
    }

    @Test
    void getExpiresInSecondsShouldConvertMinutesToSeconds() {

        assertEquals(
                900L,
                tokenService
                        .getExpiresInSeconds()
        );
    }
}