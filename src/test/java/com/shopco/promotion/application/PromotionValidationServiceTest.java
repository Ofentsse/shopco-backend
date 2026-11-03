package com.shopco.promotion.application;

import com.shopco.promotion.api.PromotionPreviewResponse;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Fast unit tests for promotion eligibility and price calculations.
 *
 * Uses a mocked repository but real Promotion and PromotionCalculationService
 * instances, so the tests exercise production discount rules without Docker,
 * database connections, or a Spring Boot application context.
 */
class PromotionValidationServiceTest {

    private PromotionRepository promotionRepository;
    private PromotionValidationService service;

    @BeforeEach
    void setUp() {
        promotionRepository = mock(PromotionRepository.class);
        service = new PromotionValidationService(
                promotionRepository,
                new PromotionCalculationService());
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value);
    }

    private static Promotion promotion(
            DiscountType type,
            String discountValue,
            String minimumOrder,
            String maximumDiscount,
            Instant startsAt,
            Instant endsAt,
            boolean active) {

        return new Promotion(
                "SAVE10",
                "October Savings",
                "Test promotion",
                type,
                amount(discountValue),
                minimumOrder == null ? null : amount(minimumOrder),
                maximumDiscount == null ? null : amount(maximumDiscount),
                startsAt,
                endsAt,
                null,
                null,
                active);
    }

    private static Promotion activePercentage() {
        return promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, null, true);
    }

    private void available(Promotion promotion) {
        when(promotionRepository.findByCodeIgnoreCase(promotion.getCode()))
                .thenReturn(Optional.of(promotion));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n "})
    void rejectsMissingOrBlankPromotionCode(String code) {
        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate(code, amount("100.00")));

        assertEquals("Promotion code must not be blank.", error.getMessage());
        verifyNoInteractions(promotionRepository);
    }

    @Test
    void rejectsNullSubtotalBeforeRepositoryLookup() {
        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", null));

        assertEquals("Order subtotal is invalid.", error.getMessage());
        verifyNoInteractions(promotionRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "-1", "-100.00"})
    void rejectsNegativeSubtotalBeforeRepositoryLookup(String subtotal) {
        assertThrows(PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", amount(subtotal)));
        verifyNoInteractions(promotionRepository);
    }

    @Test
    void normalizesPromotionCodeBeforeLookup() {
        available(activePercentage());

        PromotionPreviewResponse response = service.validate("  save10  ", amount("100.00"));

        verify(promotionRepository).findByCodeIgnoreCase("SAVE10");
        assertEquals("SAVE10", response.code());
    }

    @Test
    void missingPromotionThrowsNotFoundWithNormalizedCode() {
        when(promotionRepository.findByCodeIgnoreCase("UNKNOWN"))
                .thenReturn(Optional.empty());

        PromotionNotFoundException error = assertThrows(
                PromotionNotFoundException.class,
                () -> service.validate("  unknown  ", amount("100.00")));

        assertTrue(error.getMessage().contains("UNKNOWN"));
    }

    @Test
    void rejectsInactivePromotion() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, null, false));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", amount("100.00")));

        assertEquals("Promotion is inactive.", error.getMessage());
    }

    @Test
    void rejectsPromotionNotYetStarted() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, Instant.now().plusSeconds(3600), null, true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", amount("100.00")));

        assertEquals("Promotion has not started yet.", error.getMessage());
    }

    @Test
    void rejectsExpiredPromotion() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, Instant.now().minusSeconds(3600), true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", amount("100.00")));

        assertEquals("Promotion has expired.", error.getMessage());
    }

    @Test
    void acceptsPromotionThatHasAlreadyStarted() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, Instant.now().minusSeconds(3600), null, true));

        assertEquals(amount("10.00"),
                service.validate("SAVE10", amount("100.00")).discountAmount());
    }

    @Test
    void acceptsPromotionThatHasNotExpired() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null, null, Instant.now().plusSeconds(3600), true));

        assertEquals(amount("10.00"),
                service.validate("SAVE10", amount("100.00")).discountAmount());
    }

    @Test
    void acceptsPromotionInsideStartAndEndWindow() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                null, null,
                Instant.now().minusSeconds(3600),
                Instant.now().plusSeconds(3600), true));

        assertEquals(amount("90.00"),
                service.validate("SAVE10", amount("100.00")).totalAfterDiscount());
    }

    @Test
    void rejectsSubtotalBelowMinimumOrderAmount() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true));

        PromotionNotApplicableException error = assertThrows(
                PromotionNotApplicableException.class,
                () -> service.validate("SAVE10", amount("99.99")));

        assertEquals("Order subtotal does not meet the minimum amount required for this promotion.",
                error.getMessage());
    }

    @Test
    void acceptsSubtotalExactlyAtMinimumOrderAmount() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true));

        assertEquals(amount("90.00"),
                service.validate("SAVE10", amount("100.00")).totalAfterDiscount());
    }

    @Test
    void acceptsSubtotalAboveMinimumOrderAmount() {
        available(promotion(DiscountType.PERCENTAGE, "10.00",
                "100.00", null, null, null, true));

        assertEquals(amount("10.00"),
                service.validate("SAVE10", amount("100.01")).discountAmount());
    }

    @Test
    void returnsPercentageDiscountAndExpectedResponseFields() {
        available(activePercentage());

        PromotionPreviewResponse response = service.validate("SAVE10", amount("200.00"));

        assertAll(
                () -> assertEquals("SAVE10", response.code()),
                () -> assertEquals("October Savings", response.name()),
                () -> assertEquals(DiscountType.PERCENTAGE, response.discountType()),
                () -> assertEquals(amount("10.00"), response.discountValue()),
                () -> assertEquals(amount("200.00"), response.subtotal()),
                () -> assertEquals(amount("20.00"), response.discountAmount()),
                () -> assertEquals(amount("180.00"), response.totalAfterDiscount()),
                () -> assertEquals("ZAR", response.currency()));
    }

    @Test
    void roundsSubtotalHalfUpBeforeCalculatingDiscount() {
        available(activePercentage());

        PromotionPreviewResponse response = service.validate("SAVE10", amount("99.995"));

        assertEquals(amount("100.00"), response.subtotal());
        assertEquals(amount("10.00"), response.discountAmount());
        assertEquals(amount("90.00"), response.totalAfterDiscount());
    }

    @Test
    void roundsPercentageDiscountHalfUpToTwoDecimals() {
        available(activePercentage());

        PromotionPreviewResponse response = service.validate("SAVE10", amount("10.05"));

        assertEquals(amount("1.01"), response.discountAmount());
        assertEquals(amount("9.04"), response.totalAfterDiscount());
    }

    @Test
    void supportsFixedAmountDiscount() {
        available(promotion(DiscountType.FIXED_AMOUNT, "30.00",
                null, null, null, null, true));

        PromotionPreviewResponse response = service.validate("SAVE10", amount("100.00"));

        assertEquals(DiscountType.FIXED_AMOUNT, response.discountType());
        assertEquals(amount("30.00"), response.discountAmount());
        assertEquals(amount("70.00"), response.totalAfterDiscount());
    }

    @Test
    void capsPercentageDiscountAtConfiguredMaximum() {
        available(promotion(DiscountType.PERCENTAGE, "50.00",
                null, "15.00", null, null, true));

        PromotionPreviewResponse response = service.validate("SAVE10", amount("100.00"));

        assertEquals(amount("15.00"), response.discountAmount());
        assertEquals(amount("85.00"), response.totalAfterDiscount());
    }

    @Test
    void capsFixedDiscountAtConfiguredMaximum() {
        available(promotion(DiscountType.FIXED_AMOUNT, "70.00",
                null, "20.00", null, null, true));

        PromotionPreviewResponse response = service.validate("SAVE10", amount("100.00"));

        assertEquals(amount("20.00"), response.discountAmount());
        assertEquals(amount("80.00"), response.totalAfterDiscount());
    }

    @Test
    void discountCannotExceedOrderSubtotal() {
        available(promotion(DiscountType.FIXED_AMOUNT, "50.00",
                null, null, null, null, true));

        PromotionPreviewResponse response = service.validate("SAVE10", amount("20.00"));

        assertEquals(amount("20.00"), response.discountAmount());
        assertEquals(amount("0.00"), response.totalAfterDiscount());
    }

    @Test
    void zeroSubtotalIsAllowedAndReturnsZeroDiscount() {
        available(activePercentage());

        PromotionPreviewResponse response = service.validate("SAVE10", BigDecimal.ZERO);

        assertEquals(amount("0.00"), response.subtotal());
        assertEquals(amount("0.00"), response.discountAmount());
        assertEquals(amount("0.00"), response.totalAfterDiscount());
    }

    @Test
    void fixedDiscountRoundsToTwoDecimals() {
        available(promotion(DiscountType.FIXED_AMOUNT, "12.345",
                null, null, null, null, true));

        PromotionPreviewResponse response = service.validate("SAVE10", amount("100.00"));

        assertEquals(amount("12.35"), response.discountAmount());
        assertEquals(amount("87.65"), response.totalAfterDiscount());
    }
}
