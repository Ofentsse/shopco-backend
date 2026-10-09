package com.shopco.review.api;

import com.shopco.review.application.ProductReviewService;
import com.shopco.shared.validation.PageableValidator;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ProductReviewController {

    private static final Set<String>
            ALLOWED_SORT_FIELDS =
            Set.of();

    private final ProductReviewService
            reviewService;

    public ProductReviewController(
            ProductReviewService reviewService
    ) {

        this.reviewService =
                reviewService;
    }

    @PostMapping(
            "/products/{productId}/reviews"
    )
    @ResponseStatus(
            HttpStatus.CREATED
    )
    public ReviewResponse create(
            Authentication authentication,

            @PathVariable
            UUID productId,

            @Valid
            @RequestBody
            CreateReviewRequest request
    ) {

        return reviewService.create(
                authentication.getName(),
                productId,
                request
        );
    }

    @GetMapping(
            "/products/{productId}/reviews"
    )
    public Page<ReviewResponse> findReviews(

            @PathVariable
            UUID productId,

            Pageable pageable
    ) {

        PageableValidator.validate(
                pageable,
                ALLOWED_SORT_FIELDS
        );

        return reviewService
                .findPublishedReviews(
                        productId,
                        pageable
                );
    }

    @GetMapping(
            "/products/{productId}/reviews/summary"
    )
    public ReviewSummaryResponse getSummary(

            @PathVariable
            UUID productId
    ) {

        return reviewService
                .getSummary(
                        productId
                );
    }

    @PatchMapping(
            "/reviews/{reviewId}"
    )
    public ReviewResponse update(
            Authentication authentication,

            @PathVariable
            UUID reviewId,

            @Valid
            @RequestBody
            UpdateReviewRequest request
    ) {

        return reviewService.update(
                authentication.getName(),
                reviewId,
                request
        );
    }

    @DeleteMapping(
            "/reviews/{reviewId}"
    )
    @ResponseStatus(
            HttpStatus.NO_CONTENT
    )
    public void delete(
            Authentication authentication,

            @PathVariable
            UUID reviewId
    ) {

        reviewService.delete(
                authentication.getName(),
                reviewId
        );
    }
}