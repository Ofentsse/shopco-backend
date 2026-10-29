
package com.shopco.shared.exception;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.slf4j.MDC;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.BadCredentialsException;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionHandlerSecurityTest {

    private static final String SECRET =
            "DO_NOT_EXPOSE_TEST_SECRET";

    private final ApiExceptionHandler handler =
            new ApiExceptionHandler();

    @BeforeEach
    void setUp() {
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    /*
     * Verify that a secret never appears
     * in the returned ProblemDetail.
     */
    private void assertSecretNotExposed(
            ProblemDetail problem
    ) {

        assertFalse(
                String.valueOf(problem.getTitle())
                        .contains(SECRET)
        );

        assertFalse(
                String.valueOf(problem.getDetail())
                        .contains(SECRET)
        );

        assertFalse(
                String.valueOf(problem.getProperties())
                        .contains(SECRET)
        );
    }

    @Test
    void unexpectedExceptionMustNotExposeDetails() {

        ProblemDetail problem =
                handler.handleUnexpectedException(
                        new IllegalStateException(
                                "Internal secret: " + SECRET
                        )
                );

        assertEquals(500, problem.getStatus());

        assertEquals(
                "INTERNAL_ERROR",
                problem.getProperties().get("code")
        );

        assertSecretNotExposed(problem);
    }

    @Test
    void unexpectedExceptionShouldIncludeRequestId() {

        MDC.put(
                "requestId",
                "shopco-test-request-123"
        );

        ProblemDetail problem =
                handler.handleUnexpectedException(
                        new RuntimeException(SECRET)
                );

        assertEquals(
                "shopco-test-request-123",
                problem.getProperties().get("requestId")
        );

        assertSecretNotExposed(problem);
    }

    @Test
    void paymentProviderErrorMustNotExposeSecrets() {

        ProblemDetail problem =
                handler.handlePaymentProvider(
                        new PaymentProviderException(
                                "Provider response: " + SECRET
                        )
                );

        assertEquals(502, problem.getStatus());

        assertEquals(
                "PAYMENT_PROVIDER_UNAVAILABLE",
                problem.getProperties().get("code")
        );

        assertSecretNotExposed(problem);
    }

    @Test
    void databaseErrorMustNotExposeSqlDetails() {

        ProblemDetail problem =
                handler.handleDataIntegrityViolation(
                        new DataIntegrityViolationException(
                                "Database query contained " + SECRET
                        )
                );

        assertEquals(409, problem.getStatus());

        assertEquals(
                "DATA_CONFLICT",
                problem.getProperties().get("code")
        );

        assertSecretNotExposed(problem);
    }

    @Test
    void authenticationErrorMustNotExposeCredentials() {

        ProblemDetail problem =
                handler.handleAuthenticationException(
                        new BadCredentialsException(
                                "Invalid credentials: " + SECRET
                        )
                );

        assertEquals(401, problem.getStatus());

        assertEquals(
                "AUTHENTICATION_FAILED",
                problem.getProperties().get("code")
        );

        assertSecretNotExposed(problem);
    }

    @Test
    void missingRequestIdMustNotBeInvented() {

        ProblemDetail problem =
                handler.handleUnexpectedException(
                        new RuntimeException(SECRET)
                );

        assertNull(
                problem.getProperties().get("requestId")
        );

        assertSecretNotExposed(problem);
    }
}
