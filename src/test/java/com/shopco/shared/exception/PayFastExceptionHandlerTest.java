
package com.shopco.shared.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import static org.junit.jupiter.api.Assertions.*;

class PayFastExceptionHandlerTest {

    private final ApiExceptionHandler handler =
            new ApiExceptionHandler();

    @Test
    void invalidPayFastNotificationShouldReturn401() {

        ProblemDetail problem =
                handler.handleInvalidPaymentWebhook(
                        new InvalidPayFastNotificationException()
                );

        assertEquals(401, problem.getStatus());

        assertEquals(
                "INVALID_PAYMENT_WEBHOOK",
                problem.getProperties().get("code")
        );
    }

    @Test
    void invalidPaymentWebhookShouldStillReturn401() {

        ProblemDetail problem =
                handler.handleInvalidPaymentWebhook(
                        new InvalidPaymentWebhookException()
                );

        assertEquals(401, problem.getStatus());

        assertEquals(
                "INVALID_PAYMENT_WEBHOOK",
                problem.getProperties().get("code")
        );
    }

    @Test
    void invalidPayFastNotificationMustNotExposeInternals() {

        ProblemDetail problem =
                handler.handleInvalidPaymentWebhook(
                        new InvalidPayFastNotificationException()
                );

        assertEquals(
                "The payment notification could not be authenticated.",
                problem.getDetail()
        );

        assertNull(problem.getProperties().get("exception"));
        assertNull(problem.getProperties().get("stackTrace"));
    }
}
