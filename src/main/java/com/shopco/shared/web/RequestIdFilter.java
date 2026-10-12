package com.shopco.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter
        extends OncePerRequestFilter {

    private static final String REQUEST_ID_HEADER =
            "X-Request-ID";

    private static final String MDC_KEY =
            "requestId";

    private static final int MAX_REQUEST_ID_LENGTH =
            100;

    private static final Pattern SAFE_REQUEST_ID =
            Pattern.compile(
                    "^[A-Za-z0-9._:-]+$"
            );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String requestId =
                resolveRequestId(
                        request.getHeader(
                                REQUEST_ID_HEADER
                        )
                );

        /*
         * Make the request ID available to
         * application logging through MDC.
         */
        MDC.put(
                MDC_KEY,
                requestId
        );

        /*
         * Always return the accepted/generated
         * request ID to the client.
         */
        response.setHeader(
                REQUEST_ID_HEADER,
                requestId
        );

        try {

            filterChain.doFilter(
                    request,
                    response
            );

        } finally {

            /*
             * Thread-pool threads are reused.
             * Always remove MDC state after
             * completing the request.
             */
            MDC.remove(
                    MDC_KEY
            );
        }
    }

    private String resolveRequestId(
            String suppliedRequestId
    ) {

        if (suppliedRequestId == null) {

            return generateRequestId();
        }

        String normalized =
                suppliedRequestId.trim();

        if (normalized.isEmpty()) {

            return generateRequestId();
        }

        if (normalized.length()
                > MAX_REQUEST_ID_LENGTH) {

            return generateRequestId();
        }

        if (!SAFE_REQUEST_ID
                .matcher(normalized)
                .matches()) {

            return generateRequestId();
        }

        return normalized;
    }

    private String generateRequestId() {

        return UUID.randomUUID()
                .toString();
    }
}