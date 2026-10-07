package com.shopco.shared.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.security.access.AccessDeniedException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

        @ExceptionHandler(EmailAlreadyRegisteredException.class)
        ProblemDetail handleDuplicateEmail(
                        EmailAlreadyRegisteredException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);

                problem.setTitle("Email already registered");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        ProblemDetail handleValidation(
                        MethodArgumentNotValidException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);

                problem.setTitle("Validation failed");
                problem.setDetail(
                                "One or more request fields are invalid.");

                Map<String, String> errors = new LinkedHashMap<>();

                exception
                                .getBindingResult()
                                .getFieldErrors()
                                .forEach(error -> errors.put(
                                                error.getField(),
                                                error.getDefaultMessage()));

                problem.setProperty(
                                "errors",
                                errors);

                return problem;
        }

        @ExceptionHandler(AuthenticationException.class)
        ProblemDetail handleAuthenticationException(
                        AuthenticationException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.UNAUTHORIZED);

                problem.setTitle("Authentication failed");
                problem.setDetail("Invalid email or password.");
                problem.setProperty("code", "INVALID_CREDENTIALS");

                return problem;
        }

        @ExceptionHandler(InvalidRefreshTokenException.class)
        ProblemDetail handleInvalidRefreshToken(
                        InvalidRefreshTokenException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.UNAUTHORIZED);

                problem.setTitle("Invalid session");
                problem.setDetail(
                                "The session is invalid or has expired.");

                return problem;
        }

        @ExceptionHandler(ProductSlugAlreadyExistsException.class)
        ProblemDetail handleDuplicateProductSlug(
                        ProductSlugAlreadyExistsException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle("Product already exists");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ProductSkuAlreadyExistsException.class)
        ProblemDetail handleDuplicateSku(
                        ProductSkuAlreadyExistsException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle("SKU already exists");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(CategoryNotFoundException.class)
        ProblemDetail handleCategoryNotFound(
                        CategoryNotFoundException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle("Invalid category");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(CategoryAlreadyExistsException.class)
        ProblemDetail handleDuplicateCategory(
                        CategoryAlreadyExistsException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle("Category already exists");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ProductNotFoundException.class)
        ProblemDetail handleProductNotFound(
                        ProductNotFoundException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle("Product not found");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InvalidProductFilterException.class)
        ProblemDetail handleInvalidProductFilter(
                        InvalidProductFilterException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle("Invalid product filter");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ProductVariantNotFoundException.class)
        ProblemDetail handleProductVariantNotFound(
                        ProductVariantNotFoundException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle(
                                "Product variant not found");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(CartItemNotFoundException.class)
        ProblemDetail handleCartItemNotFound(
                        CartItemNotFoundException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle("Cart item not found");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InsufficientStockException.class)
        ProblemDetail handleInsufficientStock(
                        InsufficientStockException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle("Insufficient stock");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(EmptyCartException.class)
        ProblemDetail handleEmptyCart(
                        EmptyCartException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle("Empty cart");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InvalidIdempotencyKeyException.class)
        ProblemDetail handleInvalidIdempotencyKey(
                        InvalidIdempotencyKeyException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle(
                                "Invalid idempotency key");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(OrderNotFoundException.class)
        ProblemDetail handleOrderNotFound(
                        OrderNotFoundException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle("Order not found");
                problem.setDetail(exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InvalidOrderStateException.class)
        ProblemDetail handleInvalidOrderState(
                        InvalidOrderStateException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Invalid order state");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(PaymentAmountMismatchException.class)
        ProblemDetail handlePaymentAmountMismatch(
                        PaymentAmountMismatchException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Payment mismatch");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(PaymentEventConflictException.class)
        ProblemDetail handlePaymentEventConflict(
                        PaymentEventConflictException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Payment event conflict");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        /*
         * Generic external payment-provider failure.
         *
         * Keep this because it is provider-independent
         * and is now used by PayFast.
         */
        @ExceptionHandler(PaymentProviderException.class)
        ProblemDetail handlePaymentProvider(
                        PaymentProviderException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_GATEWAY);

                problem.setTitle(
                                "Payment provider unavailable");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        /*
         * PayFast-specific ITN validation failure.
         */
        @ExceptionHandler(InvalidPayFastNotificationException.class)
        ProblemDetail handleInvalidPayFastNotification(
                        InvalidPayFastNotificationException exception) {
                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle(
                                "Invalid PayFast notification");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(PromotionAlreadyExistsException.class)
        ProblemDetail handlePromotionAlreadyExists(
                        PromotionAlreadyExistsException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Promotion already exists");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(PromotionNotFoundException.class)
        ProblemDetail handlePromotionNotFound(
                        PromotionNotFoundException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle(
                                "Promotion not found");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(PromotionNotApplicableException.class)
        ProblemDetail handlePromotionNotApplicable(
                        PromotionNotApplicableException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle(
                                "Promotion not applicable");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ReviewAlreadyExistsException.class)
        ProblemDetail handleReviewAlreadyExists(
                        ReviewAlreadyExistsException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Review already exists");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ReviewPurchaseRequiredException.class)
        ProblemDetail handleReviewPurchaseRequired(
                        ReviewPurchaseRequiredException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.FORBIDDEN);

                problem.setTitle(
                                "Purchase required");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(ReviewNotFoundException.class)
        ProblemDetail handleReviewNotFound(
                        ReviewNotFoundException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle(
                                "Review not found");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InvalidNewsletterUnsubscribeTokenException.class)
        ProblemDetail handleInvalidNewsletterUnsubscribeToken(
                        InvalidNewsletterUnsubscribeTokenException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle(
                                "Invalid unsubscribe link");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InventoryNotFoundException.class)
        ProblemDetail handleInventoryNotFound(
                        InventoryNotFoundException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.NOT_FOUND);

                problem.setTitle(
                                "Inventory not found");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InvalidInventoryAdjustmentException.class)
        ProblemDetail handleInvalidInventoryAdjustment(
                        InvalidInventoryAdjustmentException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.BAD_REQUEST);

                problem.setTitle(
                                "Invalid inventory adjustment");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(InventoryAdjustmentConflictException.class)
        ProblemDetail handleInventoryAdjustmentConflict(
                        InventoryAdjustmentConflictException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.CONFLICT);

                problem.setTitle(
                                "Inventory adjustment conflict");

                problem.setDetail(
                                exception.getMessage());

                return problem;
        }

        @ExceptionHandler(AccessDeniedException.class)
        ProblemDetail handleAccessDenied(
                        AccessDeniedException exception) {

                ProblemDetail problem = ProblemDetail.forStatus(
                                HttpStatus.FORBIDDEN);

                problem.setTitle(
                                "Access denied");

                problem.setDetail(
                                "You do not have permission to access this resource.");

                problem.setProperty(
                                "code",
                                "ACCESS_DENIED");

                return problem;
        }
}