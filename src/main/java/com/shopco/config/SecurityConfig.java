package com.shopco.config;

import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.security.ApiAccessDeniedHandler;
import com.shopco.security.ApiAuthenticationEntryPoint;
import com.shopco.security.PublicEndpointRateLimitFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {

        return PasswordEncoderFactories
                .createDelegatingPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(
            ShopcoUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(
                        userDetailsService
                );

        provider.setPasswordEncoder(
                passwordEncoder
        );

        return new ProviderManager(
                provider
        );
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            ApiAuthenticationEntryPoint authenticationEntryPoint,
            ApiAccessDeniedHandler accessDeniedHandler
    ) throws Exception {

        PublicEndpointRateLimitFilter
                rateLimitFilter =
                new PublicEndpointRateLimitFilter();

        http
                .csrf(
                        AbstractHttpConfigurer::disable
                )

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .formLogin(
                        AbstractHttpConfigurer::disable
                )

                .httpBasic(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * Consistent API security errors.
                 *
                 * 401:
                 * missing / invalid authentication
                 *
                 * 403:
                 * authenticated but insufficient
                 * privileges
                 */
                .exceptionHandling(exceptions ->
                        exceptions

                                .authenticationEntryPoint(
                                        authenticationEntryPoint
                                )

                                .accessDeniedHandler(
                                        accessDeniedHandler
                                )
                )

                /*
                 * Public endpoint abuse protection.
                 */
                .addFilterBefore(
                        rateLimitFilter,
                        BearerTokenAuthenticationFilter.class
                )

                .authorizeHttpRequests(auth -> auth

                        /*
                         * Authentication.
                         */
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/auth/register",
                                "/api/v1/auth/login",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/logout"
                        )
                        .permitAll()

                        /*
                         * Public catalog.
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/products",
                                "/api/v1/products/**",
                                "/api/v1/categories",
                                "/api/v1/categories/**"
                        )
                        .permitAll()

                        /*
                         * Newsletter.
                         */
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/newsletter/subscriptions",
                                "/api/v1/newsletter/unsubscribe"
                        )
                        .permitAll()

                        /*
                         * PayFast server callback.
                         */
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/payments/payfast/notify"
                        )
                        .permitAll()

                        /*
                         * PayFast browser redirects.
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/payments/payfast/return",
                                "/api/v1/payments/payfast/cancel"
                        )
                        .permitAll()

                        /*
                         * Basic health endpoint.
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health"
                        )
                        .permitAll()

                        /*
                         * Administration.
                         */
                        .requestMatchers(
                                "/api/v1/admin/**"
                        )
                        .hasRole("ADMIN")

                        /*
                         * Everything else requires
                         * authentication.
                         */
                        .anyRequest()
                        .authenticated()
                )

                .oauth2ResourceServer(oauth2 ->
                        oauth2

                                /*
                                 * Apply the same 401/403
                                 * handlers specifically to
                                 * bearer-token processing.
                                 */
                                .authenticationEntryPoint(
                                        authenticationEntryPoint
                                )

                                .accessDeniedHandler(
                                        accessDeniedHandler
                                )

                                .jwt(jwt ->
                                        jwt.jwtAuthenticationConverter(
                                                jwtAuthenticationConverter
                                        )
                                )
                );

        return http.build();
    }
}