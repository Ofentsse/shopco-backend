package com.shopco.payment.payfast;

import com.shopco.shared.exception.PaymentProviderException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class PayFastValidationClient {

    private static final Duration
            CONNECT_TIMEOUT =
            Duration.ofSeconds(5);

    private static final Duration
            REQUEST_TIMEOUT =
            Duration.ofSeconds(15);

    private final PayFastProperties properties;

    private final HttpClient httpClient;

    public PayFastValidationClient(
            PayFastProperties properties
    ) {

        this.properties =
                properties;

        this.httpClient =
                HttpClient
                        .newBuilder()
                        .connectTimeout(
                                CONNECT_TIMEOUT
                        )
                        .build();
    }

    public boolean validate(
            String parameterString
    ) {

        try {

            HttpRequest request =
                    HttpRequest
                            .newBuilder()
                            .uri(
                                    URI.create(
                                            properties
                                                    .getValidateUrl()
                                    )
                            )
                            .timeout(
                                    REQUEST_TIMEOUT
                            )
                            .header(
                                    "Content-Type",
                                    "application/x-www-form-urlencoded"
                            )
                            .header(
                                    "Accept",
                                    "text/plain"
                            )
                            .POST(
                                    HttpRequest
                                            .BodyPublishers
                                            .ofString(
                                                    parameterString
                                            )
                            )
                            .build();

            HttpResponse<String> response =
                    httpClient.send(
                            request,
                            HttpResponse
                                    .BodyHandlers
                                    .ofString()
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {

                throw new PaymentProviderException(
                        "PayFast notification validation failed."
                );
            }

            return "VALID".equals(
                    response
                            .body()
                            .trim()
            );

        } catch (
                InterruptedException exception
        ) {

            Thread
                    .currentThread()
                    .interrupt();

            throw new PaymentProviderException(
                    "PayFast validation was interrupted.",
                    exception
            );

        } catch (
                IOException exception
        ) {

            throw new PaymentProviderException(
                    "Unable to communicate with PayFast.",
                    exception
            );

        } catch (
                IllegalArgumentException exception
        ) {

            throw new PaymentProviderException(
                    "PayFast validation configuration is invalid.",
                    exception
            );
        }
    }
}