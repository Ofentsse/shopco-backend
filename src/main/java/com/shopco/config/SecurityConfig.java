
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
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /*
     * =====================================================
     * PASSWORD ENCODER
     * =====================================================
     */

    @Bean
    PasswordEncoder passwordEncoder() {

        return PasswordEncoderFactories
                .createDelegatingPasswordEncoder();
    }

    /*
     * =====================================================
     * AUTHENTICATION MANAGER
     * =====================================================
     */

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

        return new ProviderManager(provider);
    }

    /*
     * =====================================================
     * CSRF TOKEN REPOSITORY
     * =====================================================
     *
     * CSRF tokens are stored in an HttpOnly cookie.
     *
     * GET /api/v1/auth/csrf
     *
     * Clients send the returned token through:
     *
     * X-XSRF-TOKEN
     */

    @Bean
    CookieCsrfTokenRepository csrfTokenRepository() {

        CookieCsrfTokenRepository repository =
                new CookieCsrfTokenRepository();

        repository.setCookiePath(
                "/api/v1/auth"
        );

        repository.setCookieCustomizer(
                cookie -> cookie.sameSite("Lax")
        );

        return repository;
    }

    /*
     * =====================================================
     * SECURITY FILTER CHAIN
     * =====================================================
     */

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            ApiAuthenticationEntryPoint authenticationEntryPoint,
            ApiAccessDeniedHandler accessDeniedHandler,
            CookieCsrfTokenRepository csrfTokenRepository
    ) throws Exception {

        PublicEndpointRateLimitFilter rateLimitFilter =
                new PublicEndpointRateLimitFilter();

        http

                /*
                 * =====================================================
                 * SECURITY RESPONSE HEADERS
                 * =====================================================
                 */

                .headers(headers -> headers

                        .contentTypeOptions(
                                Customizer.withDefaults()
                        )

                        .frameOptions(frame ->
                                frame.deny()
                        )

                        .referrerPolicy(referrer ->
                                referrer.policy(
                                        ReferrerPolicyHeaderWriter
                                                .ReferrerPolicy
                                                .NO_REFERRER
                                )
                        )

                        .contentSecurityPolicy(csp ->
                                csp.policyDirectives(
                                        "default-src 'none'; "
                                                + "base-uri 'none'; "
                                                + "frame-ancestors 'none'; "
                                                + "form-action 'none'"
                                )
                        )

                        .cacheControl(
                                Customizer.withDefaults()
                        )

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
                 * CSRF PROTECTION
                 * =====================================================
                 *
                 * Protect authentication operations
                 * which use refresh-token cookies.
                 *
                 * POST /api/v1/auth/login
                 * POST /api/v1/auth/refresh
                 * POST /api/v1/auth/logout
                 *
                 * Bearer-token API operations and
                 * PayFast notifications are not
                 * subject to this CSRF matcher.
                 */

                .csrf(csrf -> csrf

                        .csrfTokenRepository(
                                csrfTokenRepository
                        )

                        .csrfTokenRequestHandler(
                                new CsrfTokenRequestAttributeHandler()
                        )

                        /*
                         * Use the request URI minus
                         * the context path.
                         *
                         * This avoids servlet-path
                         * inconsistencies in MockMvc.
                         */

                        .requireCsrfProtectionMatcher(request -> {

                            if (!"POST".equalsIgnoreCase(
                                    request.getMethod()
                            )) {
                                return false;
                            }

                            String contextPath =
                                    request.getContextPath();

                            String requestUri =
                                    request.getRequestURI();

                            String path =
                                    requestUri.substring(
                                            contextPath.length()
                                    );

                            return switch (path) {

                                case "/api/v1/auth/login",
                                     "/api/v1/auth/refresh",
                                     "/api/v1/auth/logout" -> true;

                                default -> false;
                            };
                        })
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

                .requestCache(
                        AbstractHttpConfigurer::disable
                )

                .formLogin(
                        AbstractHttpConfigurer::disable
                )

                .httpBasic(
                        AbstractHttpConfigurer::disable
                )

                .logout(
                        AbstractHttpConfigurer::disable
                )

                /*
                 * =====================================================
                 * SECURITY ERROR HANDLING
                 * =====================================================
                 */

                .exceptionHandling(exceptions -> exceptions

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
                         * CSRF token acquisition.
                         */

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/auth/csrf"
                        )
                        .permitAll()

                        /*
                         * Authentication endpoints.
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
                         * Public product catalog.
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
                         * Health endpoint.
                         */

                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health"
                        )
                        .permitAll()

                        /*
                         * Admin endpoints.
                         */

                        .requestMatchers(
                                "/api/v1/admin/**"
                        )
                        .hasRole("ADMIN")

                        /*
                         * All other endpoints.
                         */

                        .anyRequest()
                        .authenticated()
                )

                /*
                 * =====================================================
                 * JWT RESOURCE SERVER
                 * =====================================================
                 */

                .oauth2ResourceServer(oauth2 -> oauth2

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
