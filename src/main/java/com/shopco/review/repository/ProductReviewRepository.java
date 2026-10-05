package com.shopco.review.repository;

import com.shopco.review.domain.ProductReview;
import com.shopco.review.domain.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProductReviewRepository
        extends JpaRepository<ProductReview, UUID> {

    boolean existsByUser_IdAndProduct_Id(
            UUID userId,
            UUID productId
    );

    Optional<ProductReview>
    findByIdAndUser_Id(
            UUID reviewId,
            UUID userId
    );

    Page<ProductReview>
    findAllByProduct_IdAndStatus(
            UUID productId,
            ReviewStatus status,
            Pageable pageable
    );
}