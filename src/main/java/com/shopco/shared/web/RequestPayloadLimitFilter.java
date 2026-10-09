package com.shopco.shared.web;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RequestPayloadLimitFilter
        extends OncePerRequestFilter {

    /*
     * 1 MiB.
     *
     * Current SHOP.CO API requests are JSON,
     * form-urlencoded PayFast callbacks, or
     * small administrative requests.
     *
     * File upload endpoints do not currently
     * exist.
     */
    private static final int MAX_REQUEST_BODY_BYTES =
            1024 * 1024;

    private static final int BUFFER_SIZE =
            8192;

    @Override
    protected boolean shouldNotFilter(
            HttpServletRequest request
    ) {

        if (!request
                .getRequestURI()
                .startsWith("/api/")) {

            return true;
        }

        return switch (
                request.getMethod()
                        .toUpperCase()
        ) {

            case "POST",
                 "PUT",
                 "PATCH",
                 "DELETE" -> false;

            default -> true;
        };
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            jakarta.servlet.FilterChain filterChain
    ) throws IOException,
            jakarta.servlet.ServletException {

        long declaredLength =
                request.getContentLengthLong();

        /*
         * Fast rejection when Content-Length
         * is present and already exceeds
         * the allowed size.
         */
        if (declaredLength
                > MAX_REQUEST_BODY_BYTES) {

            writePayloadTooLarge(
                    response
            );

            return;
        }

        byte[] body;

        try {

            body =
                    readBodyWithLimit(
                            request.getInputStream()
                    );

        } catch (PayloadLimitExceededException exception) {

            writePayloadTooLarge(
                    response
            );

            return;
        }

        CachedBodyRequest wrappedRequest =
                new CachedBodyRequest(
                        request,
                        body
                );

        filterChain.doFilter(
                wrappedRequest,
                response
        );
    }

    private byte[] readBodyWithLimit(
            InputStream inputStream
    ) throws IOException {

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        byte[] buffer =
                new byte[BUFFER_SIZE];

        int total =
                0;

        int read;

        while ((read =
                inputStream.read(buffer))
                != -1) {

            total += read;

            if (total
                    > MAX_REQUEST_BODY_BYTES) {

                throw new PayloadLimitExceededException();
            }

            outputStream.write(
                    buffer,
                    0,
                    read
            );
        }

        return outputStream.toByteArray();
    }

    private void writePayloadTooLarge(
            HttpServletResponse response
    ) throws IOException {

        if (response.isCommitted()) {
            return;
        }

        response.resetBuffer();

        response.setStatus(
                HttpServletResponse
                        .SC_REQUEST_ENTITY_TOO_LARGE
        );

        response.setContentType(
                "application/problem+json"
        );

        response.setCharacterEncoding(
                "UTF-8"
        );

        String body =
                """
                {
                  "type": "about:blank",
                  "title": "Payload too large",
                  "status": 413,
                  "detail": "Request body exceeds the maximum allowed size.",
                  "code": "PAYLOAD_TOO_LARGE"
                }
                """;

        ServletOutputStream outputStream =
                response.getOutputStream();

        outputStream.write(
                body.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8
                )
        );

        outputStream.flush();
    }

    private static final class CachedBodyRequest
            extends HttpServletRequestWrapper {

        private final byte[] body;

        private CachedBodyRequest(
                HttpServletRequest request,
                byte[] body
        ) {

            super(request);

            this.body =
                    body.clone();
        }

        @Override
        public ServletInputStream getInputStream() {

            ByteArrayInputStream inputStream =
                    new ByteArrayInputStream(
                            body
                    );

            return new ServletInputStream() {

                @Override
                public boolean isFinished() {

                    return inputStream
                            .available()
                            == 0;
                }

                @Override
                public boolean isReady() {

                    return true;
                }

                @Override
                public void setReadListener(
                        ReadListener readListener
                ) {

                    /*
                     * SHOP.CO currently uses
                     * synchronous MVC request
                     * processing.
                     */
                }

                @Override
                public int read() {

                    return inputStream.read();
                }

                @Override
                public int read(
                        byte[] bytes,
                        int offset,
                        int length
                ) {

                    return inputStream.read(
                            bytes,
                            offset,
                            length
                    );
                }
            };
        }

        @Override
        public java.io.BufferedReader getReader() {

            return new java.io.BufferedReader(
                    new java.io.InputStreamReader(
                            getInputStream(),
                            getCharacterEncoding()
                                    != null
                                    ? java.nio.charset.Charset
                                            .forName(
                                                    getCharacterEncoding()
                                            )
                                    : java.nio.charset.StandardCharsets.UTF_8
                    )
            );
        }

        @Override
        public int getContentLength() {

            return body.length;
        }

        @Override
        public long getContentLengthLong() {

            return body.length;
        }
    }

    private static final class
    PayloadLimitExceededException
            extends IOException {

        private PayloadLimitExceededException() {

            super(
                    "Request payload exceeds allowed size."
            );
        }
    }
}