package com.shopco.promotion.application;

import com.shopco.promotion.domain.DiscountType;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionNotApplicableException;
import com.shopco.shared.exception.PromotionNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for PromotionCheckoutService.apply().
 *
 * The repository and usage-limit service are mocked; discount calculation
 * uses the real production implementation. No database or Docker required.
 *
 * This service validates eligibility and returns an AppliedPromotion.
 * It does not itself create a PromotionRedemption reservation.
 */
class PromotionCheckoutServiceTest {

    private static final UUID USER_ID =
            UUID.fromString("0d9b5a0b-117b-451f-8b78-a421ab219d08");

    private PromotionRepository promotionRepository;
    private PromotionUsageService usageService;
    private PromotionCheckoutService service;

    @BeforeEach
    void setUp() {
        promotionRepository = mock(PromotionRepository.class);
        usageService = mock(PromotionUsageService.class);
        service = new PromotionCheckoutService(
                promotionRepository,
                new PromotionCalculationService(),
                usageService
        );
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount);
    }

    private static Promotion promotion(
            DiscountType type,
            String discount,
            String minimum,
            String maximum,
            Instant start,
            Instant end,
            boolean active) {
        return new Promotion(
                "SAVE10",
                "Checkout savings",
                "For checkout tests",
                type,
                money(discount),
                minimum == null ? null : money(minimum),
                maximum == null ? null : money(maximum),
                start,
                end,
                null,
                null,
                active
        );
    }

    private static Promotion activePercentagePromotion() {
        return promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, null, true);
    }

    private void available(Promotion promotion) {
        when(promotionRepository.findByCodeForUpdate("SAVE10"))
                .thenReturn(Optional.of(promotion));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n  \t "})
    void missingCodeSkipsPromotionAndAllDependencies(String code) {
        assertNull(service.apply(code, USER_ID, money("100.00")));
        verifyNoInteractions(promotionRepository, usageService);
    }

    @Test
    void normalizesCodeAndUsesLockedRepositoryLookup() {
        Promotion promotion = activePercentagePromotion();
        available(promotion);

        AppliedPromotion applied =
                service.apply("  save10  ", USER_ID, money("100.00"));

        assertNotNull(applied);
        assertSame(promotion, applied.promotion());
        assertEquals("SAVE10", applied.code());
        assertEquals(money("10.00"), applied.discountAmount());
        verify(promotionRepository).findByCodeForUpdate("SAVE10");
        verify(usageService).validateUsageLimits(promotion, USER_ID);
    }

    @Test
    void missingCodeThrowsNotFoundBeforeUsageValidation() {
        when(promotionRepository.findByCodeForUpdate("UNKNOWN"))
                .thenReturn(Optional.empty());

        PromotionNotFoundException error = assertThrows(
                PromotionNotFoundException.class,
                () -> service.apply(" unknown ", USER_ID, money("100.00")));

        assertTrue(error.getMessage().contains("UNKNOWN"));
        verifyNoInteractions(usageService);
    }

    @Test
    void inactivePromotionIsRejected() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, null, false));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("100.00")));

        assertEquals("Promotion is inactive.", error.getMessage());
        verifyNoInteractions(usageService);
    }

    @Test
    void futurePromotionIsRejected() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, Instant.now().plusSeconds(3600), null, true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("100.00")));

        assertEquals("Promotion has not started yet.", error.getMessage());
        verifyNoInteractions(usageService);
    }

    @Test
    void expiredPromotionIsRejected() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, Instant.now().minusSeconds(3600), true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("100.00")));

        assertEquals("Promotion has expired.", error.getMessage());
        verifyNoInteractions(usageService);
    }

    @Test
    void promotionWithCurrentDateWindowIsAccepted() {
        Promotion promotion = promotion(DiscountType.PERCENTAGE, "10.00",
                null, null,
                Instant.now().minusSeconds(3600),
                Instant.now().plusSeconds(3600), true);
        available(promotion);

        AppliedPromotion applied = service.apply("SAVE10", USER_ID, money("200.00"));

        assertEquals(money("20.00"), applied.discountAmount());
        verify(usageService).validateUsageLimits(promotion, USER_ID);
    }

    @Test
    void promotionWithPastStartAndNoEndIsAccepted() {
        Promotion promotion = promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, Instant.now().minusSeconds(3600), null, true);
        available(promotion);

        assertEquals(money("10.00"),
                service.apply("SAVE10", USER_ID, money("100.00"))
                        .discountAmount());
    }

    @Test
    void promotionWithFutureEndAndNoStartIsAccepted() {
        Promotion promotion = promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, Instant.now().plusSeconds(3600), true);
        available(promotion);

        assertEquals(money("10.00"),
                service.apply("SAVE10", USER_ID, money("100.00"))
                        .discountAmount());
    }

    @Test
    void subtotalBelowMinimumIsRejected() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("99.99")));

        assertEquals("Order subtotal does not meet the minimum amount required for this promotion.",
                error.getMessage());
        verifyNoInteractions(usageService);
    }

    @Test
    void subtotalExactlyAtMinimumIsAccepted() {
        Promotion promotion = promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true);
        available(promotion);

        assertEquals(money("10.00"),
                service.apply("SAVE10", USER_ID, money("100.00"))
                        .discountAmount());
        verify(usageService).validateUsageLimits(promotion, USER_ID);
    }

    @Test
    void subtotalAboveMinimumIsAccepted() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true));

        assertEquals(money("15.00"),
                service.apply("SAVE10", USER_ID, money("150.00"))
                        .discountAmount());
    }

    @Test
    void usageLimitFailureIsPropagatedBeforeDiscountCalculation() {
        Promotion promotion = activePercentagePromotion();
        available(promotion);
        doThrow(new PromotionNotApplicableException("Promotion usage limit has been reached."))
                .when(usageService).validateUsageLimits(promotion, USER_ID);

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("100.00")));

        assertEquals("Promotion usage limit has been reached.", error.getMessage());
        verify(usageService).validateUsageLimits(promotion, USER_ID);
    }

    @Test
    void customerUsageFailureIsPropagated() {
        Promotion promotion = activePercentagePromotion();
        available(promotion);
        doThrow(new PromotionNotApplicableException(
                "You have already reached the usage limit for this promotion."))
                .when(usageService).validateUsageLimits(promotion, USER_ID);

        assertThrows(PromotionNotApplicableException.class,
                () -> service.apply("SAVE10", USER_ID, money("100.00")));
    }

    @Test
    void percentageDiscountUsesRealCalculatorAndRounds() {
        available(promotion(DiscountType.PERCENTAGE, "12.50",
                null, null, null, null, true));

        assertEquals(money("12.50"),
                service.apply("SAVE10", USER_ID, money("100.00"))
                        .discountAmount());
    }

    @Test
    void fixedDiscountCannotExceedSubtotal() {
        available(promotion(DiscountType.FIXED_AMOUNT, "50.00",
                null, null, null, null, true));

        assertEquals(money("20.00"),
                service.apply("SAVE10", USER_ID, money("20.00"))
                        .discountAmount());
    }

    @Test
    void percentageDiscountRespectsMaximumDiscountCap() {
        available(promotion(DiscountType.PERCENTAGE, "50.00",
                null, "30.00", null, null, true));

        assertEquals(money("30.00"),
                service.apply("SAVE10", USER_ID, money("100.00"))
                        .discountAmount());
    }

    @Test
    void zeroSubtotalCanBeDiscountedToZero() {
        available(promotion(DiscountType.FIXED_AMOUNT, "50.00",
                null, null, null, null, true));

        assertEquals(money("0.00"),
                service.apply("SAVE10", USER_ID, money("0.00"))
                        .discountAmount());
    }

    @Test
    void negativeSubtotalIsRejectedByCalculatorWhenNoMinimumIsSet() {
        available(activePercentagePromotion());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> service.apply("SAVE10", USER_ID, money("-0.01")));

        assertEquals("Subtotal must not be negative.", error.getMessage());
    }

    @Test
    void nullSubtotalIsRejectedByCalculatorWhenNoMinimumIsSet() {
        available(activePercentagePromotion());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> service.apply("SAVE10", USER_ID, null));

        assertEquals("Subtotal must not be negative.", error.getMessage());
    }
}
