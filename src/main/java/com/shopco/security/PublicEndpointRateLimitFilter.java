package com.shopco.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class PublicEndpointRateLimitFilter
        extends OncePerRequestFilter {

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    private final AtomicLong requestCounter = new AtomicLong();

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Rule rule = findRule(request);

        if (rule == null) {

            filterChain.doFilter(
                    request,
                    response);

            return;
        }

        long now = Instant.now()
                .getEpochSecond();

        String clientAddress = request.getRemoteAddr();

        String key = rule.name()
                + ":"
                + clientAddress;

        AtomicBoolean allowed = new AtomicBoolean();

        AtomicLong retryAfterSeconds = new AtomicLong();

        counters.compute(
                key,
                (ignored, current) -> {

                    long windowSeconds = rule.window()
                            .toSeconds();

                    /*
                     * Start a new fixed window.
                     */
                    if (current == null
                            || now >= current.expiresAt()) {

                        allowed.set(true);

                        return new Counter(
                                1,
                                now + windowSeconds);
                    }

                    /*
                     * Limit reached.
                     */
                    if (current.count() >= rule.limit()) {

                        allowed.set(false);

                        retryAfterSeconds.set(
                                Math.max(
                                        1,
                                        current.expiresAt()
                                                - now));

                        return current;
                    }

                    allowed.set(true);

                    return new Counter(
                            current.count() + 1,
                            current.expiresAt());
                });

        cleanupExpiredCounters(now);

        if (!allowed.get()) {

            reject(
                    response,
                    retryAfterSeconds.get());

            return;
        }

        filterChain.doFilter(
                request,
                response);
    }

    private Rule findRule(
            HttpServletRequest request) {

        if (!HttpMethod.POST.matches(
                request.getMethod())) {

            return null;
        }

        String path = request.getRequestURI();

        return switch (path) {

            case "/api/v1/auth/login" ->
                new Rule(
                        "login",
                        10,
                        Duration.ofMinutes(1));

            case "/api/v1/auth/register" ->
                new Rule(
                        "register",
                        5,
                        Duration.ofMinutes(10));

            case "/api/v1/auth/refresh" ->
                new Rule(
                        "refresh",
                        30,
                        Duration.ofMinutes(1));

            case "/api/v1/auth/logout" ->
                new Rule(
                        "logout",
                        30,
                        Duration.ofMinutes(1));

            case "/api/v1/newsletter/subscriptions" ->
                new Rule(
                        "newsletter-subscribe",
                        10,
                        Duration.ofMinutes(1));

            case "/api/v1/newsletter/unsubscribe" ->
                new Rule(
                        "newsletter-unsubscribe",
                        20,
                        Duration.ofMinutes(1));

            default ->
                null;
        };
    }

    private void reject(
            HttpServletResponse response,
            long retryAfterSeconds) throws IOException {

        response.setStatus(
                HttpStatus.TOO_MANY_REQUESTS.value());

        response.setContentType(
                MediaType.APPLICATION_PROBLEM_JSON_VALUE);

        response.setHeader(
                "Retry-After",
                String.valueOf(
                        retryAfterSeconds));

        response.setHeader(
                "Cache-Control",
                "no-store");

        response.getWriter()
                .write("""
                        {
                          "title": "Too many requests",
                          "status": 429,
                          "detail": "Too many requests have been received. Please try again later."
                        }
                        """);
    }

    private void cleanupExpiredCounters(
            long now) {

        /*
         * Avoid scanning the map on every request.
         */
        long count = requestCounter
                .incrementAndGet();

        if (count % 1024 != 0) {
            return;
        }

        counters
                .entrySet()
                .removeIf(entry -> now >= entry
                        .getValue()
                        .expiresAt());
    }

    private record Rule(
            String name,
            int limit,
            Duration window) {
    }

    private record Counter(
            int count,
            long expiresAt) {
    }
}