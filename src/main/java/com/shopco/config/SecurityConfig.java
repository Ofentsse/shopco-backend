
package com.shopco.config;

import com.shopco.auth.security.ShopcoUserDetailsService;
import com.shopco.security.ApiAccessDeniedHandler;
import com.shopco.security.ApiAuthenticationEntryPoint;
import com.shopco.security.PublicEndpointRateLimitFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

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
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return new ProviderManager(provider);
    }

    /*
     * =====================================================
     * CSRF TOKEN REPOSITORY
     * =====================================================
     *
     * Preserve the existing HttpOnly CSRF cookie.
     *
     * GET /api/v1/auth/csrf
     *
     * Browser sends the token in:
     *
     * X-XSRF-TOKEN
     */

    @Bean
    CookieCsrfTokenRepository csrfTokenRepository() {

        CookieCsrfTokenRepository repository =
                new CookieCsrfTokenRepository();

        repository.setCookiePath("/api/v1/auth");

        repository.setCookieCustomizer(
                cookie -> cookie.sameSite("Lax")
        );

        return repository;
    }

    /*
     * =====================================================
     * CORS CONFIGURATION
     * =====================================================
     *
     * Allowed origins are loaded from:
     *
     * shopco.cors.allowed-origins
     *
     * Example:
     *
     * https://shop.example.com,https://admin.example.com
     *
     * An empty value permits no cross-origin
     * browser access.
     *
     * Wildcard origins are not permitted.
     *
     * The production profile permits HTTPS
     * origins only.
     */

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(

            @Value("${shopco.cors.allowed-origins:}")
            String configuredOrigins,

            Environment environment
    ) {

        List<String> allowedOrigins =
                Arrays.stream(configuredOrigins.split(","))
                        .map(String::trim)
                        .filter(value -> !value.isBlank())
                        .distinct()
                        .toList();

        boolean production =
                environment.acceptsProfiles(
                        Profiles.of("prod")
                );

        for (String origin : allowedOrigins) {

            validateCorsOrigin(origin, production);
        }

        CorsConfiguration configuration =
                new CorsConfiguration();

        configuration.setAllowedOrigins(
                allowedOrigins
        );

        /*
         * Required for browser requests carrying
         * the HttpOnly refresh-token cookie.
         *
         * Never combine credentials with
         * wildcard allowed origins.
         */
        configuration.setAllowCredentials(true);

        configuration.setAllowedMethods(
                List.of(
                        "GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"
                )
        );

        configuration.setAllowedHeaders(
                List.of(
                        "Authorization",
                        "Content-Type",
                        "X-XSRF-TOKEN",
                        "X-Request-ID",
                        "Accept"
                )
        );

        configuration.setExposedHeaders(
                List.of("X-Request-ID")
        );

        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        /*
         * Apply browser CORS policy to the API.
         *
         * Actuator endpoints do not need to be
         * accessible from browser frontends.
         */
        source.registerCorsConfiguration(
                "/api/**",
                configuration
        );

        return source;
    }

    /*
     * =====================================================
     * VALIDATE CORS ORIGINS
     * =====================================================
     *
     * Reject wildcards, malformed URLs,
     * credentials, paths, queries and fragments.
     */

    private void validateCorsOrigin(
            String origin,
            boolean production
    ) {

        final URI uri;

        try {

            uri = URI.create(origin);

        } catch (IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "Invalid Shopco CORS origin.",
                    exception
            );
        }

        String scheme =
                uri.getScheme() == null
                        ? ""
                        : uri.getScheme()
                                .toLowerCase(Locale.ROOT);

        boolean http = "http".equals(scheme);
        boolean https = "https".equals(scheme);

        if (!uri.isAbsolute()
                || uri.getHost() == null
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || (uri.getRawPath() != null
                    && !uri.getRawPath().isEmpty())
                || (!http && !https)) {

            throw new IllegalStateException(
                    "Shopco CORS origins must be exact HTTP(S) origins without paths or wildcards."
            );
        }

        if (production && !https) {

            throw new IllegalStateException(
                    "Production CORS origins must use HTTPS."
            );
        }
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
                 * CORS
                 * =====================================================
                 *
                 * Process permitted browser preflight
                 * requests before authentication.
                 */

                .cors(Customizer.withDefaults())

                /*
                 * =====================================================
                 * SECURITY HEADERS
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
                                        .maxAgeInSeconds(31_536_000)
                        )
                )

                /*
                 * =====================================================
                 * CSRF PROTECTION
                 * =====================================================
                 *
                 * Protect authentication requests
                 * that use browser cookies.
                 *
                 * Do not remove this matcher.
                 */

                .csrf(csrf -> csrf

                        .csrfTokenRepository(
                                csrfTokenRepository
                        )

                        .csrfTokenRequestHandler(
                                new CsrfTokenRequestAttributeHandler()
                        )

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
                 * SECURITY EXCEPTION HANDLING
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
                 * PUBLIC RATE LIMITING
                 * =====================================================
                 */

                .addFilterBefore(
                        rateLimitFilter,
                        BearerTokenAuthenticationFilter.class
                )

                /*
                 * =====================================================
                 * AUTHORIZATION RULES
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
                         * Public authentication.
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
                         * PayFast notifications.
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
                         * Public health monitoring.
                         *
                         * Only these specific probe
                         * endpoints are permitted.
                         */
                        .requestMatchers(
                                HttpMethod.GET,
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness"
                        )
                        .permitAll()

                        /*
                         * Admin API.
                         */
                        .requestMatchers(
                                "/api/v1/admin/**"
                        )
                        .hasRole("ADMIN")

                        /*
                         * All remaining API requests.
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
