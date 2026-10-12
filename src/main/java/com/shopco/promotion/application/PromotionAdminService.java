package com.shopco.promotion.application;

import com.shopco.promotion.api.admin.CreatePromotionRequest;
import com.shopco.promotion.api.admin.PromotionResponse;
import com.shopco.promotion.api.admin.UpdatePromotionRequest;
import com.shopco.promotion.domain.Promotion;
import com.shopco.promotion.repository.PromotionRepository;
import com.shopco.shared.exception.PromotionAlreadyExistsException;
import com.shopco.shared.exception.PromotionNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class PromotionAdminService {

    private final PromotionRepository promotionRepository;

    public PromotionAdminService(
            PromotionRepository promotionRepository
    ) {
        this.promotionRepository =
                promotionRepository;
    }

    @Transactional
    public PromotionResponse create(
            CreatePromotionRequest request
    ) {

        String normalizedCode =
                normalizeCode(
                        request.code()
                );

        if (promotionRepository
                .existsByCodeIgnoreCase(
                        normalizedCode
                )) {

            throw new PromotionAlreadyExistsException(
                    normalizedCode
            );
        }

        Promotion promotion =
                new Promotion(
                        normalizedCode,
                        request.name(),
                        request.description(),
                        request.discountType(),
                        request.discountValue(),
                        request.minimumOrderAmount(),
                        request.maximumDiscountAmount(),
                        request.startsAt(),
                        request.endsAt(),
                        request.maxTotalUses(),
                        request.maxUsesPerCustomer(),
                        request.active()
                );

        Promotion saved =
                promotionRepository.save(
                        promotion
                );

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Page<PromotionResponse> findAll(
            Pageable pageable
    ) {

        return promotionRepository
                .findAll(pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public PromotionResponse findById(
            UUID promotionId
    ) {

        Promotion promotion =
                findPromotion(
                        promotionId
                );

        return toResponse(
                promotion
        );
    }

    @Transactional
    public PromotionResponse update(
            UUID promotionId,
            UpdatePromotionRequest request
    ) {

        Promotion promotion =
                findPromotion(
                        promotionId
                );

        promotion.updateDetails(
                request.name(),
                request.description(),
                request.minimumOrderAmount(),
                request.maximumDiscountAmount(),
                request.startsAt(),
                request.endsAt(),
                request.maxTotalUses(),
                request.maxUsesPerCustomer()
        );

        return toResponse(
                promotion
        );
    }

    @Transactional
    public PromotionResponse updateStatus(
            UUID promotionId,
            boolean active
    ) {

        Promotion promotion =
                findPromotion(
                        promotionId
                );

        if (active) {
            promotion.activate();
        } else {
            promotion.deactivate();
        }

        return toResponse(
                promotion
        );
    }

    private Promotion findPromotion(
            UUID promotionId
    ) {

        return promotionRepository
                .findById(
                        promotionId
                )
                .orElseThrow(
                        () ->
                                new PromotionNotFoundException(
                                        promotionId
                                )
                );
    }

    private String normalizeCode(
            String code
    ) {

        return code
                .trim()
                .toUpperCase(
                        Locale.ROOT
                );
    }

    private PromotionResponse toResponse(
            Promotion promotion
    ) {

        return new PromotionResponse(
                promotion.getId(),
                promotion.getCode(),
                promotion.getName(),
                promotion.getDescription(),

                promotion.getDiscountType(),
                promotion.getDiscountValue(),
                promotion.getCurrency(),

                promotion.getMinimumOrderAmount(),
                promotion.getMaximumDiscountAmount(),

                promotion.getStartsAt(),
                promotion.getEndsAt(),

                promotion.getMaxTotalUses(),
                promotion.getMaxUsesPerCustomer(),

                promotion.isActive(),

                promotion.getVersion(),

                promotion.getCreatedAt(),
                promotion.getUpdatedAt()
        );
    }
}