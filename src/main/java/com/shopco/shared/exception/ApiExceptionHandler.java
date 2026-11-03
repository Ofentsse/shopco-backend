package com.shopco.shared.exception;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

        private static final Logger LOGGER = LoggerFactory.getLogger(
                        ApiExceptionHandler.class);

        /*
         * =========================================================
         * VALIDATION
         * =========================================================
         */

        @ExceptionHandler(MethodArgumentNotValidException.class)
        ProblemDetail handleValidation(
                        MethodArgumentNotValidException exception) {

                ProblemDetail problem = problem(
                                HttpStatus.BAD_REQUEST,
                                "Validation failed",
                                "One or more request fields are invalid.",
                                "VALIDATION_FAILED");

                Map<String, String> errors = new LinkedHashMap<>();

                exception
                                .getBindingResult()
                                .getFieldErrors()
                                .forEach(
                                                error -> errors.putIfAbsent(
                                                                error.getField(),
                                                                error.getDefaultMessage()));

                problem.setProperty(
                                "errors",
                                errors);

                return problem;
        }

        @ExceptionHandler(HandlerMethodValidationException.class)
        ProblemDetail handleMethodValidation(
                        HandlerMethodValidationException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Validation failed",
                                "One or more request parameters are invalid.",
                                "VALIDATION_FAILED");
        }

        @ExceptionHandler(ConstraintViolationException.class)
        ProblemDetail handleConstraintViolation(
                        ConstraintViolationException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Validation failed",
                                "One or more request values are invalid.",
                                "VALIDATION_FAILED");
        }

        /*
         * =========================================================
         * MALFORMED REQUESTS
         * =========================================================
         */

        @ExceptionHandler(MethodArgumentTypeMismatchException.class)
        ProblemDetail handleTypeMismatch(
                        MethodArgumentTypeMismatchException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Invalid request parameter",
                                "One or more request parameters have an invalid format.",
                                "INVALID_PARAMETER");
        }

        @ExceptionHandler(HttpMessageNotReadableException.class)
        ProblemDetail handleUnreadableBody(
                        HttpMessageNotReadableException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Malformed request",
                                "The request body is missing or contains invalid JSON.",
                                "MALFORMED_REQUEST");
        }

        @ExceptionHandler({
                        MissingRequestHeaderException.class,
                        MissingServletRequestParameterException.class
        })
        ProblemDetail handleMissingRequestValue(
                        Exception exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Missing request value",
                                "A required request value is missing.",
                                "MISSING_REQUEST_VALUE");
        }

        @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
        ProblemDetail handleUnsupportedMediaType(
                        HttpMediaTypeNotSupportedException exception) {

                return problem(
                                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                                "Unsupported media type",
                                "The request content type is not supported.",
                                "UNSUPPORTED_MEDIA_TYPE");
        }

        @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
        ProblemDetail handleMethodNotSupported(
                        HttpRequestMethodNotSupportedException exception) {

                return problem(
                                HttpStatus.METHOD_NOT_ALLOWED,
                                "Method not allowed",
                                "The HTTP method is not supported for this resource.",
                                "METHOD_NOT_ALLOWED");
        }

        /*
         * =========================================================
         * PAGINATION
         * =========================================================
         */

        @ExceptionHandler(InvalidPaginationException.class)
        ProblemDetail handleInvalidPagination(
                        InvalidPaginationException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Invalid pagination",
                                "The pagination or sorting parameters are invalid.",
                                "INVALID_PAGINATION");
        }

        /*
         * =========================================================
         * AUTHENTICATION / AUTHORIZATION
         * =========================================================
         */

        @ExceptionHandler(AuthenticationException.class)
        ProblemDetail handleAuthenticationException(
                        AuthenticationException exception) {

                return problem(
                                HttpStatus.UNAUTHORIZED,
                                "Authentication failed",
                                "Invalid authentication credentials.",
                                "AUTHENTICATION_FAILED");
        }

        @ExceptionHandler(AccessDeniedException.class)
        ProblemDetail handleAccessDenied(
                        AccessDeniedException exception) {

                return problem(
                                HttpStatus.FORBIDDEN,
                                "Access denied",
                                "You do not have permission to access this resource.",
                                "ACCESS_DENIED");
        }

        @ExceptionHandler(InvalidRefreshTokenException.class)
        ProblemDetail handleInvalidRefreshToken(
                        InvalidRefreshTokenException exception) {

                return problem(
                                HttpStatus.UNAUTHORIZED,
                                "Invalid session",
                                "The session is invalid or has expired.",
                                "INVALID_SESSION");
        }

        @ExceptionHandler(EmailAlreadyRegisteredException.class)
        ProblemDetail handleDuplicateEmail(
                        EmailAlreadyRegisteredException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Email already registered",
                                "An account using this email address already exists.",
                                "EMAIL_ALREADY_REGISTERED");
        }

        /*
         * =========================================================
         * CATALOG
         * =========================================================
         */

        @ExceptionHandler(ProductSlugAlreadyExistsException.class)
        ProblemDetail handleDuplicateProductSlug(
                        ProductSlugAlreadyExistsException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Product already exists",
                                "A product using this slug already exists.",
                                "PRODUCT_SLUG_CONFLICT");
        }

        @ExceptionHandler(ProductSkuAlreadyExistsException.class)
        ProblemDetail handleDuplicateSku(
                        ProductSkuAlreadyExistsException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "SKU already exists",
                                "A product variant using this SKU already exists.",
                                "SKU_CONFLICT");
        }

        @ExceptionHandler(CategoryNotFoundException.class)
        ProblemDetail handleCategoryNotFound(
                        CategoryNotFoundException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Invalid category",
                                "One or more supplied categories are invalid.",
                                "INVALID_CATEGORY");
        }

        @ExceptionHandler(CategoryAlreadyExistsException.class)
        ProblemDetail handleDuplicateCategory(
                        CategoryAlreadyExistsException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Category already exists",
                                "A category using these details already exists.",
                                "CATEGORY_CONFLICT");
        }

        @ExceptionHandler(ProductNotFoundException.class)
        ProblemDetail handleProductNotFound(
                        ProductNotFoundException exception) {

                return problem(
                                HttpStatus.NOT_FOUND,
                                "Product not found",
                                "The requested product could not be found.",
                                "PRODUCT_NOT_FOUND");
        }

        @ExceptionHandler(ProductVariantNotFoundException.class)
        ProblemDetail handleProductVariantNotFound(
                        ProductVariantNotFoundException exception) {

                return problem(
                                HttpStatus.NOT_FOUND,
                                "Product variant not found",
                                "The requested product variant could not be found.",
                                "PRODUCT_VARIANT_NOT_FOUND");
        }

        @ExceptionHandler(InvalidProductFilterException.class)
        ProblemDetail handleInvalidProductFilter(
                        InvalidProductFilterException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Invalid product filter",
                                "One or more product filter values are invalid.",
                                "INVALID_PRODUCT_FILTER");
        }

        /*
         * =========================================================
         * CART
         * =========================================================
         */

        @ExceptionHandler(CartItemNotFoundException.class)
        ProblemDetail handleCartItemNotFound(
                        CartItemNotFoundException exception) {

                return problem(
                                HttpStatus.NOT_FOUND,
                                "Cart item not found",
                                "The requested cart item could not be found.",
                                "CART_ITEM_NOT_FOUND");
        }

        @ExceptionHandler(InsufficientStockException.class)
        ProblemDetail handleInsufficientStock(
                        InsufficientStockException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Insufficient stock",
                                "The requested quantity is not currently available.",
                                "INSUFFICIENT_STOCK");
        }

        @ExceptionHandler(EmptyCartException.class)
        ProblemDetail handleEmptyCart(
                        EmptyCartException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Empty cart",
                                "The cart does not contain any items.",
                                "EMPTY_CART");
        }

        /*
         * =========================================================
         * ORDERS
         * =========================================================
         */

        @ExceptionHandler(InvalidIdempotencyKeyException.class)
        ProblemDetail handleInvalidIdempotencyKey(
                        InvalidIdempotencyKeyException exception) {

                return problem(
                                HttpStatus.BAD_REQUEST,
                                "Invalid idempotency key",
                                "A valid Idempotency-Key header is required.",
                                "INVALID_IDEMPOTENCY_KEY");
        }

        @ExceptionHandler(OrderNotFoundException.class)
        ProblemDetail handleOrderNotFound(
                        OrderNotFoundException exception) {

                return problem(
                                HttpStatus.NOT_FOUND,
                                "Order not found",
                                "The requested order could not be found.",
                                "ORDER_NOT_FOUND");
        }

        @ExceptionHandler(InvalidOrderStateException.class)
        ProblemDetail handleInvalidOrderState(
                        InvalidOrderStateException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Invalid order state",
                                "The requested operation cannot be performed on this order.",
                                "INVALID_ORDER_STATE");
        }

        /*
         * =========================================================
         * PAYMENTS
         * =========================================================
         */

        @ExceptionHandler(PaymentAmountMismatchException.class)
        ProblemDetail handlePaymentAmountMismatch(
                        PaymentAmountMismatchException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Payment mismatch",
                                "The payment details do not match the order.",
                                "PAYMENT_MISMATCH");
        }

        @ExceptionHandler(PaymentEventConflictException.class)
        ProblemDetail handlePaymentEventConflict(
                        PaymentEventConflictException exception) {

                return problem(
                                HttpStatus.CONFLICT,
                                "Payment event conflict",
                                "The payment event conflicts with an existing payment record.",
                                "PAYMENT_EVENT_CONFLICT");
        }

        @ExceptionHandler(PaymentProviderException.class)
        ProblemDetail handlePaymentProvider(
                        PaymentProviderException exception) {

                LOGGER.warn(
                                "Payment provider operation failed. requestId={}",
                                currentRequestId());

                return problem(
                                HttpStatus.BAD_GATEWAY,
                                "Payment provider unavailable",
                                "The payment provider could not complete the request.",
                                "PAYMENT_PROVIDER_UNAVAILABLE");
        }

        @ExceptionHandler({
                        InvalidPaymentWebhookException.class,
                        InvalidPayFastNotificationException.class
        })
        ProblemDetail handleInvalidPaymentWebhook(
                        RuntimeException exception) {

                LOGGER.warn(
                                "Rejected invalid payment webhook. requestId={}",
                                currentRequestId());

                return problem(
                                HttpStatus.UNAUTHORIZED,
                                "Invalid payment webhook",
                                "The payment notification could not be authenticated.",
                                "INVALID_PAYMENT_WEBHOOK");
        }

        @ExceptionHandler(PaymentReferenceNotFoundException.class)
        ProblemDetail handlePaymentReferenceNotFound(
                        PaymentReferenceNotFoundException exception) {

                return problem(
                                HttpStatus.NOT_FOUND,
                                "Payment reference not found",
                                "The requested payment reference could not be found.",
                                "PAYMENT_REFERENCE_NOT_FOUND");
        }

        /*
         * =========================================================
         * DATABASE CONSTRAINTS
         * =========================================================
         *
         * Never return SQL exceptions, table names,
         * constraint names, or Hibernate messages.
         */
        @ExceptionHandler(DataIntegrityViolationException.class)
        ProblemDetail handleDataIntegrityViolation(
                        DataIntegrityViolationException exception) {

                LOGGER.warn(
                                "Database constraint conflict. requestId={}",
                                currentRequestId());

                return problem(
                                HttpStatus.CONFLICT,
                                "Request conflict",
                                "The request conflicts with existing data.",
                                "DATA_CONFLICT");
        }

        /*
         * =========================================================
         * LAST-RESORT FALLBACK
         * =========================================================
         *
         * This is deliberately generic.
         *
         * Never return:
         *
         * exception.getMessage()
         * exception class names
         * SQL errors
         * stack traces
         * provider response bodies
         */
        @ExceptionHandler(Exception.class)
        ProblemDetail handleUnexpectedException(
                        Exception exception) {

                /*
                 * Do not put exception.getMessage()
                 * into this log statement because some
                 * downstream exceptions may contain
                 * sensitive implementation details.
                 */
                LOGGER.error(
                                "Unhandled application error. requestId={} exceptionType={}",
                                currentRequestId(),
                                exception
                                                .getClass()
                                                .getName());

                return problem(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "Internal server error",
                                "An unexpected error occurred while processing the request.",
                                "INTERNAL_ERROR");
        }

        /*
         * =========================================================
         * PROBLEM DETAIL FACTORY
         * =========================================================
         */

        private ProblemDetail problem(
                        HttpStatus status,
                        String title,
                        String detail,
                        String code) {

                ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                                status,
                                detail);

                problem.setTitle(
                                title);

                problem.setProperty(
                                "code",
                                code);

                String requestId = currentRequestId();

                if (requestId != null
                                && !requestId.isBlank()) {

                        problem.setProperty(
                                        "requestId",
                                        requestId);
                }

                return problem;
        }

        private String currentRequestId() {

                return MDC.get(
                                "requestId");
        }
}