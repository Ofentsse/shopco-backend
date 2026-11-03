
package com.shopco.shared.web;

import jakarta.servlet.ServletException;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdFilterTest {

    private final RequestIdFilter filter =
            new RequestIdFilter();

    @Test
    void missingRequestIdShouldGenerateUuid()
            throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                (req, res) -> {

                    String requestId =
                            response.getHeader("X-Request-ID");

                    assertNotNull(requestId);

                    assertDoesNotThrow(
                            () -> UUID.fromString(requestId)
                    );

                    assertEquals(
                            requestId,
                            MDC.get("requestId")
                    );
                }
        );

        assertNull(MDC.get("requestId"));
    }

    @Test
    void validRequestIdShouldBePreserved()
            throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.addHeader(
                "X-Request-ID",
                "shopco-request-123"
        );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                (req, res) -> {

                    assertEquals(
                            "shopco-request-123",
                            MDC.get("requestId")
                    );
                }
        );

        assertEquals(
                "shopco-request-123",
                response.getHeader("X-Request-ID")
        );

        assertNull(MDC.get("requestId"));
    }

    @Test
    void unsafeRequestIdShouldBeReplaced()
            throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.addHeader(
                "X-Request-ID",
                "invalid\nrequest"
        );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                (req, res) -> {

                    String requestId =
                            response.getHeader("X-Request-ID");

                    assertNotNull(requestId);

                    assertDoesNotThrow(
                            () -> UUID.fromString(requestId)
                    );
                }
        );

        assertNull(MDC.get("requestId"));
    }

    @Test
    void oversizedRequestIdShouldBeReplaced()
            throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.addHeader(
                "X-Request-ID",
                "a".repeat(101)
        );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                (req, res) -> {

                    String requestId =
                            response.getHeader("X-Request-ID");

                    assertNotNull(requestId);

                    assertDoesNotThrow(
                            () -> UUID.fromString(requestId)
                    );
                }
        );

        assertNull(MDC.get("requestId"));
    }

    @Test
    void mdcShouldBeClearedWhenRequestFails() {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        assertThrows(
                ServletException.class,
                () -> filter.doFilter(
                        request,
                        response,
                        (req, res) -> {

                            assertNotNull(
                                    MDC.get("requestId")
                            );

                            throw new ServletException(
                                    "Simulated request failure"
                            );
                        }
                )
        );

        assertNull(MDC.get("requestId"));
    }
}
