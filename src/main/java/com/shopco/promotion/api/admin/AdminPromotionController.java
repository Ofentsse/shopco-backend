package com.shopco.promotion.api.admin;

import com.shopco.promotion.application.PromotionAdminService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(
        "/api/v1/admin/promotions"
)
public class AdminPromotionController {

    private final PromotionAdminService promotionAdminService;

    public AdminPromotionController(
            PromotionAdminService promotionAdminService
    ) {
        this.promotionAdminService =
                promotionAdminService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse create(
            @Valid
            @RequestBody
            CreatePromotionRequest request
    ) {

        return promotionAdminService
                .create(
                        request
                );
    }

    @GetMapping
    public Page<PromotionResponse> findAll(
            Pageable pageable
    ) {

        return promotionAdminService
                .findAll(
                        pageable
                );
    }

    @GetMapping("/{promotionId}")
    public PromotionResponse findById(
            @PathVariable
            UUID promotionId
    ) {

        return promotionAdminService
                .findById(
                        promotionId
                );
    }

    @PatchMapping("/{promotionId}")
    public PromotionResponse update(
            @PathVariable
            UUID promotionId,

            @Valid
            @RequestBody
            UpdatePromotionRequest request
    ) {

        return promotionAdminService
                .update(
                        promotionId,
                        request
                );
    }

    @PatchMapping(
            "/{promotionId}/status"
    )
    public PromotionResponse updateStatus(
            @PathVariable
            UUID promotionId,

            @Valid
            @RequestBody
            UpdatePromotionStatusRequest request
    ) {

        return promotionAdminService
                .updateStatus(
                        promotionId,
                        request.active()
                );
    }
}