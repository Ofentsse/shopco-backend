package com.shopco.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {

    private static final int MINIMUM_HS256_KEY_BYTES = 32;

    @Bean
    SecretKey jwtSecretKey(
            @Value("${security.jwt.secret}")
            String encodedSecret
    ) {

        if (encodedSecret == null
                || encodedSecret.isBlank()) {

            throw new IllegalStateException(
                    "JWT secret must be configured."
            );
        }

        byte[] secretBytes;

        try {

            secretBytes =
                    Base64.getDecoder()
                            .decode(
                                    encodedSecret.trim()
                            );

        } catch (IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "JWT secret must be valid Base64.",
                    exception
            );
        }

        if (secretBytes.length
                < MINIMUM_HS256_KEY_BYTES) {

            throw new IllegalStateException(
                    "JWT secret must decode to at least 32 bytes for HS256."
            );
        }

        return new SecretKeySpec(
                secretBytes,
                "HmacSHA256"
        );
    }

    @Bean
    JwtEncoder jwtEncoder(
            SecretKey secretKey
    ) {

        return NimbusJwtEncoder
                .withSecretKey(secretKey)
                .algorithm(
                        MacAlgorithm.HS256
                )
                .build();
    }

    @Bean
    JwtDecoder jwtDecoder(
            SecretKey secretKey,

            @Value("${security.jwt.issuer}")
            String issuer
    ) {

        if (issuer == null
                || issuer.isBlank()) {

            throw new IllegalStateException(
                    "JWT issuer must be configured."
            );
        }

        NimbusJwtDecoder decoder =
                NimbusJwtDecoder
                        .withSecretKey(
                                secretKey
                        )
                        .macAlgorithm(
                                MacAlgorithm.HS256
                        )
                        .build();

        decoder.setJwtValidator(
                JwtValidators
                        .createDefaultWithIssuer(
                                issuer.trim()
                        )
        );

        return decoder;
    }

    @Bean
    JwtAuthenticationConverter
    jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter roles =
                new JwtGrantedAuthoritiesConverter();

        roles.setAuthoritiesClaimName(
                "roles"
        );

        /*
         * Tokens already contain:
         *
         * ROLE_CUSTOMER
         * ROLE_ADMIN
         *
         * so Spring must not add another prefix.
         */
        roles.setAuthorityPrefix("");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(
                roles
        );

        return converter;
    }
}