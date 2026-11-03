
package com.shopco.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PublicEndpointRateLimitFilterTest {

    private final PublicEndpointRateLimitFilter filter =
            new PublicEndpointRateLimitFilter();

    private MockHttpServletResponse sendRequest(
            String method,
            String path,
            String remoteAddress,
            String forwardedFor,
            AtomicInteger passedRequests
    ) throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest(method, path);

        request.setRemoteAddr(remoteAddress);

        if (forwardedFor != null) {
            request.addHeader(
                    "X-Forwarded-For",
                    forwardedFor
            );
        }

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                (req, res) -> passedRequests.incrementAndGet()
        );

        return response;
    }

    @Test
    void loginShouldAllowTenRequestsThenReject()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 10; i++) {

            MockHttpServletResponse response =
                    sendRequest(
                            "POST",
                            "/api/v1/auth/login",
                            "192.0.2.10",
                            null,
                            passed
                    );

            assertEquals(200, response.getStatus());
        }

        MockHttpServletResponse rejected =
                sendRequest(
                        "POST",
                        "/api/v1/auth/login",
                        "192.0.2.10",
                        null,
                        passed
                );

        assertEquals(429, rejected.getStatus());
        assertEquals(10, passed.get());

        assertNotNull(
                rejected.getHeader("Retry-After")
        );

        assertTrue(
                Integer.parseInt(
                        rejected.getHeader("Retry-After")
                ) >= 1
        );

        assertEquals(
                "no-store",
                rejected.getHeader("Cache-Control")
        );

        assertTrue(
                rejected.getContentAsString()
                        .contains("Too many requests")
        );
    }

    @Test
    void registrationShouldRejectSixthRequest()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 5; i++) {

            MockHttpServletResponse response =
                    sendRequest(
                            "POST",
                            "/api/v1/auth/register",
                            "192.0.2.20",
                            null,
                            passed
                    );

            assertEquals(200, response.getStatus());
        }

        MockHttpServletResponse rejected =
                sendRequest(
                        "POST",
                        "/api/v1/auth/register",
                        "192.0.2.20",
                        null,
                        passed
                );

        assertEquals(429, rejected.getStatus());
        assertEquals(5, passed.get());
    }

    @Test
    void forgedForwardedHeadersMustNotBypassLimit()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 1; i <= 10; i++) {

            MockHttpServletResponse response =
                    sendRequest(
                            "POST",
                            "/api/v1/auth/login",
                            "192.0.2.30",
                            "198.51.100." + i,
                            passed
                    );

            assertEquals(200, response.getStatus());
        }

        MockHttpServletResponse rejected =
                sendRequest(
                        "POST",
                        "/api/v1/auth/login",
                        "192.0.2.30",
                        "203.0.113.99",
                        passed
                );

        assertEquals(429, rejected.getStatus());
        assertEquals(10, passed.get());
    }

    @Test
    void differentRemoteAddressesShouldHaveSeparateLimits()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 10; i++) {

            sendRequest(
                    "POST",
                    "/api/v1/auth/login",
                    "192.0.2.40",
                    null,
                    passed
            );
        }

        MockHttpServletResponse secondClient =
                sendRequest(
                        "POST",
                        "/api/v1/auth/login",
                        "192.0.2.41",
                        null,
                        passed
                );

        assertEquals(200, secondClient.getStatus());

        MockHttpServletResponse firstClientRejected =
                sendRequest(
                        "POST",
                        "/api/v1/auth/login",
                        "192.0.2.40",
                        null,
                        passed
                );

        assertEquals(429, firstClientRejected.getStatus());
        assertEquals(11, passed.get());
    }

    @Test
    void differentEndpointsShouldHaveIndependentLimits()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 10; i++) {

            sendRequest(
                    "POST",
                    "/api/v1/auth/login",
                    "192.0.2.50",
                    null,
                    passed
            );
        }

        MockHttpServletResponse refresh =
                sendRequest(
                        "POST",
                        "/api/v1/auth/refresh",
                        "192.0.2.50",
                        null,
                        passed
                );

        assertEquals(200, refresh.getStatus());
        assertEquals(11, passed.get());
    }

    @Test
    void getRequestsShouldNotBeRateLimited()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 15; i++) {

            MockHttpServletResponse response =
                    sendRequest(
                            "GET",
                            "/api/v1/auth/login",
                            "192.0.2.60",
                            null,
                            passed
                    );

            assertEquals(200, response.getStatus());
        }

        assertEquals(15, passed.get());
    }

    @Test
    void unrelatedEndpointsShouldPassThrough()
            throws Exception {

        AtomicInteger passed = new AtomicInteger();

        for (int i = 0; i < 15; i++) {

            MockHttpServletResponse response =
                    sendRequest(
                            "POST",
                            "/api/v1/products",
                            "192.0.2.70",
                            null,
                            passed
                    );

            assertEquals(200, response.getStatus());
        }

        assertEquals(15, passed.get());
    }
}
