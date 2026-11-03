package com.shopco.promotion.application;

import com.shopco.promotion.api.admin.CreatePromotionRequest;
import com.shopco.promotion.api.admin.PromotionResponse;
import com.shopco.promotion.api.admin.UpdatePromotionRequest;
import com.shopco.promotion.domain.DiscountType;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionAlreadyExistsException;
import com.shopco.shared.exception.PromotionNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for admin promotion operations, using real Promotion domain objects.
 * The repository is mocked; no database, Docker, or Spring application context is needed.
 */
@ExtendWith(MockitoExtension.class)
class PromotionAdminServiceTest {

    private static final UUID PROMOTION_ID =
            UUID.fromString("a7b920fc-155b-42f4-90af-7d109e56534f");
    private static final Instant START = Instant.parse("2026-11-01T00:00:00Z");
    private static final Instant END = Instant.parse("2026-12-01T00:00:00Z");

    @Mock
    PromotionRepository promotionRepository;

    @InjectMocks
    PromotionAdminService service;

    @Test
    void create_normalizesCodeAndMapsAllResponseFields() {
        CreatePromotionRequest request = request("  spring20  ", "20.00", DiscountType.PERCENTAGE);
        when(promotionRepository.save(any(Promotion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PromotionResponse response = service.create(request);

        ArgumentCaptor<Promotion> captor = ArgumentCaptor.forClass(Promotion.class);
        verify(promotionRepository).existsByCodeIgnoreCase("SPRING20");
        verify(promotionRepository).save(captor.capture());
        Promotion saved = captor.getValue();
        assertEquals("SPRING20", saved.getCode());
        assertEquals("Spring Sale", response.name());
        assertEquals("Selected items", response.description());
        assertEquals(DiscountType.PERCENTAGE, response.discountType());
        assertEquals(new BigDecimal("20.00"), response.discountValue());
        assertEquals("ZAR", response.currency());
        assertEquals(new BigDecimal("100.00"), response.minimumOrderAmount());
        assertEquals(new BigDecimal("50.00"), response.maximumDiscountAmount());
        assertEquals(START, response.startsAt());
        assertEquals(END, response.endsAt());
        assertEquals(100, response.maxTotalUses());
        assertEquals(2, response.maxUsesPerCustomer());
        assertTrue(response.active());
    }

    @Test
    void create_rejectsDuplicateCodeIgnoringCase() {
        when(promotionRepository.existsByCodeIgnoreCase("SPRING20")).thenReturn(true);

        assertThrows(PromotionAlreadyExistsException.class,
                () -> service.create(request(" spring20 ", "20.00", DiscountType.PERCENTAGE)));

        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void create_allowsFixedDiscountAboveOneHundredRand() {
        when(promotionRepository.save(any(Promotion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PromotionResponse response = service.create(
                request(" FIXED150 ", "150.00", DiscountType.FIXED_AMOUNT));

        assertEquals("FIXED150", response.code());
        assertEquals(DiscountType.FIXED_AMOUNT, response.discountType());
        assertEquals(new BigDecimal("150.00"), response.discountValue());
    }

    @Test
    void create_preservesInactiveState() {
        when(promotionRepository.save(any(Promotion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        CreatePromotionRequest base = request("OFF", "10.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest inactive = new CreatePromotionRequest(
                base.code(), base.name(), base.description(), base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), base.maximumDiscountAmount(),
                base.startsAt(), base.endsAt(), base.maxTotalUses(),
                base.maxUsesPerCustomer(), false);

        assertFalse(service.create(inactive).active());
    }

    @Test
    void create_rejectsBlankCode() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("   ", "20.00", DiscountType.PERCENTAGE)));
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void create_rejectsBlankName() {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest blankName = new CreatePromotionRequest(
                base.code(), "  ", base.description(), base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), base.maximumDiscountAmount(),
                base.startsAt(), base.endsAt(), base.maxTotalUses(),
                base.maxUsesPerCustomer(), base.active());

        assertThrows(IllegalArgumentException.class, () -> service.create(blankName));
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void create_rejectsNullDiscountType() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("CODE", "20.00", null)));
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void create_rejectsZeroDiscountValue() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("CODE", "0.00", DiscountType.FIXED_AMOUNT)));
    }

    @Test
    void create_rejectsPercentageAboveHundred() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(request("CODE", "100.01", DiscountType.PERCENTAGE)));
    }

    @Test
    void create_rejectsDateWindowEndingAtStart() {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest invalid = new CreatePromotionRequest(
                base.code(), base.name(), base.description(), base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), base.maximumDiscountAmount(),
                START, START, base.maxTotalUses(), base.maxUsesPerCustomer(), base.active());

        assertThrows(IllegalArgumentException.class, () -> service.create(invalid));
    }

    @Test
    void create_rejectsNegativeMinimumOrder() {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest invalid = new CreatePromotionRequest(
                base.code(), base.name(), base.description(), base.discountType(),
                base.discountValue(), new BigDecimal("-1.00"), base.maximumDiscountAmount(),
                base.startsAt(), base.endsAt(), base.maxTotalUses(),
                base.maxUsesPerCustomer(), base.active());

        assertThrows(IllegalArgumentException.class, () -> service.create(invalid));
    }

    @Test
    void create_rejectsNegativeMaximumDiscount() {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest invalid = new CreatePromotionRequest(
                base.code(), base.name(), base.description(), base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), new BigDecimal("-0.01"),
                base.startsAt(), base.endsAt(), base.maxTotalUses(),
                base.maxUsesPerCustomer(), base.active());

        assertThrows(IllegalArgumentException.class, () -> service.create(invalid));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void create_rejectsNonPositiveTotalUseLimit(int totalUses) {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest invalid = new CreatePromotionRequest(
                base.code(), base.name(), base.description(), base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), base.maximumDiscountAmount(),
                base.startsAt(), base.endsAt(), totalUses,
                base.maxUsesPerCustomer(), base.active());

        assertThrows(IllegalArgumentException.class, () -> service.create(invalid));
    }

    @Test
    void create_trimsOptionalDescriptionOrConvertsBlankToNull() {
        CreatePromotionRequest base = request("CODE", "20.00", DiscountType.PERCENTAGE);
        CreatePromotionRequest request = new CreatePromotionRequest(
                base.code(), base.name(), "   ", base.discountType(),
                base.discountValue(), base.minimumOrderAmount(), base.maximumDiscountAmount(),
                base.startsAt(), base.endsAt(), base.maxTotalUses(),
                base.maxUsesPerCustomer(), base.active());
        when(promotionRepository.save(any(Promotion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        assertNull(service.create(request).description());
    }

    @Test
    void findAll_preservesPaginationAndMapsResults() {
        Pageable pageable = PageRequest.of(0, 5);
        Promotion first = promotion("FIRST", true);
        Promotion second = promotion("SECOND", false);
        when(promotionRepository.findAll(pageable))
                .thenReturn(new PageImpl<>(List.of(first, second), pageable, 2));

        Page<PromotionResponse> result = service.findAll(pageable);

        assertEquals(2, result.getTotalElements());
        assertEquals(0, result.getNumber());
        assertEquals(5, result.getSize());
        assertEquals(List.of("FIRST", "SECOND"),
                result.getContent().stream().map(PromotionResponse::code).toList());
        assertTrue(result.getContent().get(0).active());
        assertFalse(result.getContent().get(1).active());
        verify(promotionRepository).findAll(pageable);
    }

    @Test
    void findAll_returnsEmptyPageWithoutErrors() {
        Pageable pageable = PageRequest.of(0, 10);
        when(promotionRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        Page<PromotionResponse> result = service.findAll(pageable);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    void findById_returnsMappedPromotion() {
        Promotion promotion = promotion("WELCOME", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));

        PromotionResponse result = service.findById(PROMOTION_ID);

        assertEquals(PROMOTION_ID, result.id());
        assertEquals("WELCOME", result.code());
        assertEquals("ZAR", result.currency());
        assertEquals(DiscountType.PERCENTAGE, result.discountType());
    }

    @Test
    void findById_throwsWhenPromotionDoesNotExist() {
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.empty());

        assertThrows(PromotionNotFoundException.class,
                () -> service.findById(PROMOTION_ID));
    }

    @Test
    void update_changesEditableDetailsWithoutChangingCodeOrDiscount() {
        Promotion promotion = promotion("ORIGINAL", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));
        UpdatePromotionRequest request = new UpdatePromotionRequest(
                "  Updated name  ", "  Updated description  ",
                new BigDecimal("200.00"), new BigDecimal("60.00"),
                START, END, 50, 1);

        PromotionResponse response = service.update(PROMOTION_ID, request);

        assertEquals("ORIGINAL", response.code());
        assertEquals("Updated name", response.name());
        assertEquals("Updated description", response.description());
        assertEquals(new BigDecimal("200.00"), response.minimumOrderAmount());
        assertEquals(new BigDecimal("60.00"), response.maximumDiscountAmount());
        assertEquals(50, response.maxTotalUses());
        assertEquals(1, response.maxUsesPerCustomer());
        assertEquals(new BigDecimal("20.00"), response.discountValue());
        // The managed entity is updated through JPA dirty checking, not save().
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void update_blankDescriptionBecomesNull() {
        Promotion promotion = promotion("CODE", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));

        PromotionResponse response = service.update(PROMOTION_ID,
                new UpdatePromotionRequest("Still valid", "  ", null, null,
                        null, null, null, null));

        assertNull(response.description());
        assertNull(response.minimumOrderAmount());
    }

    @Test
    void update_rejectsInvalidDateWindow() {
        Promotion promotion = promotion("CODE", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));
        UpdatePromotionRequest invalid = new UpdatePromotionRequest(
                "Name", "Description", null, null, END, START, null, null);

        assertThrows(IllegalArgumentException.class,
                () -> service.update(PROMOTION_ID, invalid));
    }

    @Test
    void update_rejectsBlankName() {
        Promotion promotion = promotion("CODE", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));

        assertThrows(IllegalArgumentException.class,
                () -> service.update(PROMOTION_ID,
                        new UpdatePromotionRequest("  ", null, null, null,
                                null, null, null, null)));
    }

    @Test
    void update_throwsWhenPromotionNotFound() {
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.empty());

        assertThrows(PromotionNotFoundException.class,
                () -> service.update(PROMOTION_ID,
                        new UpdatePromotionRequest("Name", null, null, null,
                                null, null, null, null)));
    }

    @Test
    void updateStatus_activatesInactivePromotion() {
        Promotion promotion = promotion("OFF", false);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));

        PromotionResponse result = service.updateStatus(PROMOTION_ID, true);

        assertTrue(result.active());
        assertTrue(promotion.isActive());
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void updateStatus_deactivatesActivePromotion() {
        Promotion promotion = promotion("ON", true);
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.of(promotion));

        PromotionResponse result = service.updateStatus(PROMOTION_ID, false);

        assertFalse(result.active());
        assertFalse(promotion.isActive());
        verify(promotionRepository, never()).save(any(Promotion.class));
    }

    @Test
    void updateStatus_throwsWhenPromotionNotFound() {
        when(promotionRepository.findById(PROMOTION_ID)).thenReturn(Optional.empty());

        assertThrows(PromotionNotFoundException.class,
                () -> service.updateStatus(PROMOTION_ID, true));
    }

    private static CreatePromotionRequest request(
            String code, String discountValue, DiscountType discountType) {
        return new CreatePromotionRequest(
                code, "Spring Sale", "Selected items", discountType,
                new BigDecimal(discountValue), new BigDecimal("100.00"),
                new BigDecimal("50.00"), START, END, 100, 2, true);
    }

    private static Promotion promotion(String code, boolean active) {
        Promotion promotion = new Promotion(
                code, "Spring Sale", "Selected items", DiscountType.PERCENTAGE,
                new BigDecimal("20.00"), new BigDecimal("100.00"),
                new BigDecimal("50.00"), START, END, 100, 2, active);
        ReflectionTestUtils.setField(promotion, "id", PROMOTION_ID);
        return promotion;
    }
}
