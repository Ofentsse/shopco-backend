
package com.shopco.config;

import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SecurityCorsConfigurationTest {

    private final SecurityConfig securityConfig =
            new SecurityConfig();

    /*
     * =====================================================
     * CORS CONFIGURATION FACTORY
     * =====================================================
     *
     * SecurityConfig expects:
     *
     * corsConfigurationSource(
     *     String configuredOrigins,
     *     Environment environment
     * )
     */

    private UrlBasedCorsConfigurationSource corsSource(
            String configuredOrigins,
            String... activeProfiles
    ) {

        MockEnvironment environment =
                new MockEnvironment();

        environment.setActiveProfiles(activeProfiles);

        return securityConfig.corsConfigurationSource(
                configuredOrigins,
                environment
        );
    }

    /*
     * =====================================================
     * PREFLIGHT REQUEST FACTORY
     * =====================================================
     */

    private MockHttpServletRequest preflight(
            String origin
    ) {

        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "OPTIONS",
                        "/api/v1/auth/refresh"
                );

        request.addHeader(
                HttpHeaders.ORIGIN,
                origin
        );

        request.addHeader(
                HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD,
                "POST"
        );

        request.addHeader(
                HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS,
                "X-XSRF-TOKEN, Content-Type"
        );

        return request;
    }

    /*
     * =====================================================
     * TEST 1 — ALLOWED FRONTEND
     * =====================================================
     */

    @Test
    void allowedFrontendPreflightShouldSucceed()
            throws IOException {

        UrlBasedCorsConfigurationSource source =
                corsSource(
                        "https://shopco.example.com"
                );

        MockHttpServletRequest request =
                preflight(
                        "https://shopco.example.com"
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        CorsConfiguration configuration =
                source.getCorsConfiguration(request);

        assertNotNull(configuration);

        boolean accepted =
                new DefaultCorsProcessor()
                        .processRequest(
                                configuration,
                                request,
                                response
                        );

        assertTrue(accepted);

        assertEquals(
                "https://shopco.example.com",
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN
                )
        );

        assertEquals(
                "true",
                response.getHeader(
                        HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS
                )
        );
    }

    /*
     * =====================================================
     * TEST 2 — REJECT UNKNOWN ORIGIN
     * =====================================================
     */

    @Test
    void unknownFrontendOriginShouldBeRejected()
            throws IOException {

        UrlBasedCorsConfigurationSource source =
                corsSource(
                        "https://shopco.example.com"
                );

        MockHttpServletRequest request =
                preflight(
                        "https://untrusted.example.com"
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        boolean accepted =
                new DefaultCorsProcessor()
                        .processRequest(
                                source.getCorsConfiguration(request),
                                request,
                                response
                        );

        assertFalse(accepted);

        assertEquals(
                403,
                response.getStatus()
        );
    }

    /*
     * =====================================================
     * TEST 3 — EMPTY ORIGIN ALLOWLIST
     * =====================================================
     */

    @Test
    void emptyOriginConfigurationShouldDenyCrossOrigin() {

        UrlBasedCorsConfigurationSource source =
                corsSource("");

        MockHttpServletRequest request =
                preflight(
                        "https://shopco.example.com"
                );

        CorsConfiguration configuration =
                source.getCorsConfiguration(request);

        assertNotNull(configuration);

        assertNull(
                configuration.checkOrigin(
                        "https://shopco.example.com"
                )
        );
    }

    /*
     * =====================================================
     * TEST 4 — REJECT WILDCARD ORIGINS
     * =====================================================
     */

    @Test
    void wildcardOriginsShouldBeRejected() {

        assertThrows(
                IllegalStateException.class,
                () -> corsSource("*")
        );
    }

    /*
     * =====================================================
     * TEST 5 — REJECT INSECURE REMOTE HTTP
     * =====================================================
     */

    @Test
    void insecureRemoteHttpOriginShouldBeRejected() {

        assertThrows(
                IllegalStateException.class,
                () -> corsSource(
                        "http://shopco.example.com",
                        "prod"
                )
        );
    }

    /*
     * =====================================================
     * TEST 6 — ALLOW LOCAL FRONTEND
     * =====================================================
     */

    @Test
    void localFrontendShouldBeAllowed() {

        UrlBasedCorsConfigurationSource source =
                corsSource(
                        "http://localhost:5173"
                );

        CorsConfiguration configuration =
                source.getCorsConfiguration(
                        preflight("http://localhost:5173")
                );

        assertNotNull(configuration);

        assertEquals(
                "http://localhost:5173",
                configuration.checkOrigin(
                        "http://localhost:5173"
                )
        );
    }

    /*
     * =====================================================
     * TEST 7 — NO API CORS POLICY ON ACTUATOR
     * =====================================================
     */

    @Test
    void actuatorEndpointsShouldNotHaveApiCorsPolicy() {

        UrlBasedCorsConfigurationSource source =
                corsSource(
                        "https://shopco.example.com"
                );

        MockHttpServletRequest request =
                new MockHttpServletRequest(
                        "OPTIONS",
                        "/actuator/health"
                );

        assertNull(
                source.getCorsConfiguration(request)
        );
    }
}
