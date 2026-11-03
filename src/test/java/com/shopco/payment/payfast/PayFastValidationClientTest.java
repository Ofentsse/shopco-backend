package com.shopco.payment.payfast;

import com.shopco.shared.exception.PaymentProviderException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for PayFast's server-to-server ITN verification request.
 * Uses an in-process loopback HTTP server: no Docker, internet or real PayFast calls.
 */
class PayFastValidationClientTest {

    private HttpServer server;
    private PayFastValidationClient client;

    private final AtomicReference<String> responseBody = new AtomicReference<>("VALID");
    private final AtomicReference<Integer> responseStatus = new AtomicReference<>(200);
    private final AtomicReference<String> requestMethod = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> accept = new AtomicReference<>();

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/validate", exchange -> {
            try {
                requestMethod.set(exchange.getRequestMethod());
                contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
                accept.set(exchange.getRequestHeaders().getFirst("Accept"));
                requestBody.set(new String(
                        exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

                byte[] bytes = responseBody.get().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/plain");
                exchange.sendResponseHeaders(responseStatus.get(), bytes.length == 0 ? -1 : bytes.length);
                if (bytes.length > 0) {
                    exchange.getResponseBody().write(bytes);
                }
            } finally {
                exchange.close();
            }
        });
        server.start();
        client = new PayFastValidationClient(properties(validateUrl()));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void validResponseIsAccepted() {
        assertTrue(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void validResponseWithSurroundingWhitespaceIsAccepted() {
        responseBody.set("  VALID\r\n");
        assertTrue(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void invalidResponseIsRejected() {
        responseBody.set("INVALID");
        assertFalse(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void lowerCaseValidResponseIsRejected() {
        responseBody.set("valid");
        assertFalse(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void emptyResponseIsRejected() {
        responseBody.set("");
        assertFalse(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void responseWithExtraWordsIsRejected() {
        responseBody.set("VALID EXTRA");
        assertFalse(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void otherSuccessfulHttpStatusIsAcceptedWhenBodyIsValid() {
        responseStatus.set(201);
        assertTrue(client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void badRequestHttpStatusThrowsProviderException() {
        responseStatus.set(400);
        assertThrows(PaymentProviderException.class,
                () -> client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void serverErrorHttpStatusThrowsProviderException() {
        responseStatus.set(503);
        assertThrows(PaymentProviderException.class,
                () -> client.validate("m_payment_id=ORDER-42"));
    }

    @Test
    void sendsExactFormBodyAndExpectedHeaders() {
        String canonicalBody = "m_payment_id=ORDER-42&amount_gross=125.50&name_first=Jane+Doe";

        assertTrue(client.validate(canonicalBody));

        assertEquals("POST", requestMethod.get());
        assertEquals(canonicalBody, requestBody.get());
        assertEquals("application/x-www-form-urlencoded", contentType.get());
        assertEquals("text/plain", accept.get());
    }

    @Test
    void malformedValidationUrlThrowsProviderException() {
        PayFastValidationClient invalidClient =
                new PayFastValidationClient(properties("http://[invalid-url"));

        assertThrows(PaymentProviderException.class,
                () -> invalidClient.validate("m_payment_id=ORDER-42"));
    }

    private String validateUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/validate";
    }

    private static PayFastProperties properties(String validateUrl) {
        return new PayFastProperties(
                true,
                "https://sandbox.payfast.co.za/eng/process",
                validateUrl,
                "http://localhost:8080/payments/return",
                "http://localhost:8080/payments/cancel",
                "http://localhost:8080/payments/notify",
                "10000100",
                "test-merchant-key",
                "test-passphrase",
                false
        );
    }
}
