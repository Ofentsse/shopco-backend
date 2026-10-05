package com.shopco.review.application;

import com.shopco.review.api.admin.AdminReviewResponse;
import com.shopco.review.domain.ProductReview;
import com.shopco.review.domain.ReviewStatus;
import com.shopco.review.repository.ProductReviewRepository;
import com.shopco.shared.exception.ReviewNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminProductReviewService {

    private final ProductReviewRepository
            reviewRepository;

    public AdminProductReviewService(
            ProductReviewRepository reviewRepository
    ) {

        this.reviewRepository =
                reviewRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminReviewResponse> findAll(
            ReviewStatus status,
            Pageable pageable
    ) {

        Page<ProductReview> reviews;

        if (status == null) {

            reviews =
                    reviewRepository
                            .findAll(
                                    pageable
                            );

        } else {

            reviews =
                    reviewRepository
                            .findAllByStatus(
                                    status,
                                    pageable
                            );
        }

        return reviews.map(
                this::toResponse
        );
    }

    @Transactional
    public AdminReviewResponse updateStatus(
            UUID reviewId,
            ReviewStatus status
    ) {

        ProductReview review =
                reviewRepository
                        .findById(
                                reviewId
                        )
                        .orElseThrow(
                                ReviewNotFoundException::new
                        );

        if (status == ReviewStatus.PUBLISHED) {

            review.publish();

        } else if (status == ReviewStatus.HIDDEN) {

            review.hide();
        }

        return toResponse(
                review
        );
    }

    private AdminReviewResponse toResponse(
            ProductReview review
    ) {

        return new AdminReviewResponse(
                review.getId(),

                review
                        .getProduct()
                        .getId(),

                review
                        .getProduct()
                        .getName(),

                review
                        .getUser()
                        .getId(),

                review
                        .getUser()
                        .getFirstName(),

                review
                        .getUser()
                        .getLastName(),

                review.getRating(),

                review.getTitle(),

                review.getBody(),

                review.getStatus(),

                review.isVerifiedPurchase(),

                review.getCreatedAt(),

                review.getUpdatedAt()
        );
    }
}