package com.shopco.review.api.admin;

import com.shopco.review.application.AdminProductReviewService;
import com.shopco.review.domain.ReviewStatus;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(
        "/api/v1/admin/reviews"
)
@PreAuthorize(
        "hasRole('ADMIN')"
)
public class AdminProductReviewController {

    private final AdminProductReviewService
            reviewService;

    public AdminProductReviewController(
            AdminProductReviewService reviewService
    ) {

        this.reviewService =
                reviewService;
    }

    @GetMapping
    public Page<AdminReviewResponse> findAll(
            @RequestParam(
                    required = false
            )
            ReviewStatus status,

            Pageable pageable
    ) {

        return reviewService.findAll(
                status,
                pageable
        );
    }

    @PatchMapping(
            "/{reviewId}/status"
    )
    public AdminReviewResponse updateStatus(
            @PathVariable
            UUID reviewId,

            @Valid
            @RequestBody
            UpdateReviewStatusRequest request
    ) {

        return reviewService
                .updateStatus(
                        reviewId,
                        request.status()
                );
    }
}