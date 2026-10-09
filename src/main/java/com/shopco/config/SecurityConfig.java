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
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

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

                /*
                 * =====================================================
                 * SECURITY RESPONSE HEADERS
                 * =====================================================
                 */
                .headers(headers -> headers

                        /*
                         * Prevent browsers from guessing
                         * response content types.
                         *
                         * X-Content-Type-Options: nosniff
                         */
                        .contentTypeOptions(
                                Customizer.withDefaults()
                        )

                        /*
                         * Prevent SHOP.CO API responses
                         * from being embedded in frames.
                         *
                         * X-Frame-Options: DENY
                         */
                        .frameOptions(frame ->
                                frame.deny()
                        )

                        /*
                         * Do not send the referring URL
                         * to another origin.
                         *
                         * Referrer-Policy: no-referrer
                         */
                        .referrerPolicy(referrer ->
                                referrer.policy(
                                        ReferrerPolicyHeaderWriter
                                                .ReferrerPolicy
                                                .NO_REFERRER
                                )
                        )

                        /*
                         * SHOP.CO backend responses are API
                         * responses and do not execute scripts,
                         * styles, images or embedded content.
                         *
                         * This CSP is intentionally strict.
                         */
                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives(
                                        "default-src 'none'; "
                                                + "base-uri 'none'; "
                                                + "frame-ancestors 'none'; "
                                                + "form-action 'none'"
                                )
                        )

                        /*
                         * Prevent authenticated and sensitive API
                         * responses from being stored in browser
                         * caches.
                         *
                         * Cache-Control:
                         * no-cache, no-store, max-age=0,
                         * must-revalidate
                         *
                         * Pragma: no-cache
                         * Expires: 0
                         */
                        .cacheControl(
                                Customizer.withDefaults()
                        )

                        /*
                         * HTTPS-only protection.
                         *
                         * Spring Security sends HSTS only when
                         * the request is considered secure.
                         *
                         * Local HTTP development therefore
                         * continues to work normally.
                         *
                         * Do not enable preload yet.
                         * We can revisit preload when the
                         * production domain is final.
                         */
                        .httpStrictTransportSecurity(hsts ->
                                hsts
                                        .includeSubDomains(true)
                                        .preload(false)
                                        .maxAgeInSeconds(
                                                31_536_000
                                        )
                        )
                )

                /*
                 * =====================================================
                 * CSRF
                 * =====================================================
                 *
                 * Current SHOP.CO API uses stateless bearer JWT
                 * authentication.
                 *
                 * Refresh token cookie posture will be revisited
                 * when the frontend deployment model is finalized.
                 */
                .csrf(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * =====================================================
                 * STATELESS SESSION MANAGEMENT
                 * =====================================================
                 */
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                /*
                 * No server-side request cache is needed
                 * for a stateless REST API.
                 */
                .requestCache(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * Browser login mechanisms are not used.
                 */
                .formLogin(
                        AbstractHttpConfigurer::disable
                )

                .httpBasic(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * Spring Security's built-in logout assumes
                 * session-oriented authentication.
                 *
                 * SHOP.CO has its own /api/v1/auth/logout
                 * endpoint.
                 */
                .logout(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * =====================================================
                 * CONSISTENT API SECURITY ERRORS
                 * =====================================================
                 *
                 * 401:
                 * missing / invalid authentication
                 *
                 * 403:
                 * authenticated but insufficient privileges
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
                 * =====================================================
                 * PUBLIC ENDPOINT RATE LIMITING
                 * =====================================================
                 */
                .addFilterBefore(
                        rateLimitFilter,
                        BearerTokenAuthenticationFilter.class
                )

                /*
                 * =====================================================
                 * AUTHORIZATION
                 * =====================================================
                 */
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

                /*
                 * =====================================================
                 * JWT RESOURCE SERVER
                 * =====================================================
                 */
                .oauth2ResourceServer(oauth2 ->
                        oauth2

                                /*
                                 * Apply the same 401/403 handlers
                                 * specifically to bearer-token
                                 * processing.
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