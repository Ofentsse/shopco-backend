
package com.shopco.payment.api;

import com.shopco.payment.application.PayFastNotificationService;
import com.shopco.payment.application.PayFastPaymentService;
import com.shopco.shared.exception.ApiExceptionHandler;
import com.shopco.shared.exception.InvalidPayFastNotificationException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PayFastPaymentControllerSecurityTest {

    private static final String NOTIFY_URL =
            "/api/v1/payments/payfast/notify";

    private PayFastNotificationService notificationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        PayFastPaymentService paymentService =
                mock(PayFastPaymentService.class);

        notificationService =
                mock(PayFastNotificationService.class);

        PayFastPaymentController controller =
                new PayFastPaymentController(
                        paymentService,
                        notificationService
                );

        mockMvc = MockMvcBuilders
                .standaloneSetup(controller)
                .setControllerAdvice(
                        new ApiExceptionHandler()
                )
                .build();
    }

    @Test
    void webhookMustPreserveRawBodyAndRemoteAddress()
            throws Exception {

        byte[] rawBody = (
                "m_payment_id=shopco-test-001"
                + "&payment_status=COMPLETE"
                + "&amount_gross=125.00"
                + "&signature=test-signature"
        ).getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(
                post(NOTIFY_URL)
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .content(rawBody)
                        .with(request -> {

                            request.setRemoteAddr(
                                    "203.0.113.10"
                            );

                            return request;
                        })
        ).andExpect(status().isOk());

        ArgumentCaptor<byte[]> bodyCaptor =
                ArgumentCaptor.forClass(byte[].class);

        verify(notificationService).process(
                bodyCaptor.capture(),
                eq("203.0.113.10")
        );

        assertArrayEquals(
                rawBody,
                bodyCaptor.getValue()
        );
    }

    @Test
    void forgedForwardingHeadersMustNotOverrideRemoteAddress()
            throws Exception {

        byte[] rawBody =
                "payment_status=COMPLETE"
                        .getBytes(StandardCharsets.UTF_8);

        mockMvc.perform(
                post(NOTIFY_URL)
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .header(
                                "X-Forwarded-For",
                                "198.51.100.99"
                        )
                        .header(
                                "X-Real-IP",
                                "198.51.100.100"
                        )
                        .header(
                                "Forwarded",
                                "for=198.51.100.101"
                        )
                        .content(rawBody)
                        .with(request -> {

                            request.setRemoteAddr(
                                    "203.0.113.20"
                            );

                            return request;
                        })
        ).andExpect(status().isOk());

        verify(notificationService).process(
                any(byte[].class),
                eq("203.0.113.20")
        );
    }

    @Test
    void invalidPayFastNotificationMustReturn401()
            throws Exception {

        doThrow(
                new InvalidPayFastNotificationException()
        ).when(notificationService).process(
                any(byte[].class),
                anyString()
        );

        mockMvc.perform(
                post(NOTIFY_URL)
                        .contentType(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                        .content(
                                "payment_status=INVALID"
                        )
                        .with(request -> {

                            request.setRemoteAddr(
                                    "203.0.113.30"
                            );

                            return request;
                        })
        )
        .andExpect(status().isUnauthorized())
        .andExpect(
                jsonPath("$.code")
                        .value("INVALID_PAYMENT_WEBHOOK")
        )
        .andExpect(
                jsonPath("$.detail")
                        .value(
                                "The payment notification could not be authenticated."
                        )
        );
    }
}
