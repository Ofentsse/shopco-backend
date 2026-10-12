package com.shopco.review.repository;

import com.shopco.review.domain.ProductReview;
import com.shopco.review.domain.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ProductReviewRepository
        extends JpaRepository<ProductReview, UUID> {

    boolean existsByUser_IdAndProduct_Id(
            UUID userId,
            UUID productId
    );

    Optional<ProductReview> findByIdAndUser_Id(
            UUID reviewId,
            UUID userId
    );

    Page<ProductReview> findAllByProduct_IdAndStatus(
            UUID productId,
            ReviewStatus status,
            Pageable pageable
    );

    Page<ProductReview> findAllByStatus(
            ReviewStatus status,
            Pageable pageable
    );

    @Query("""
            select
                avg(r.rating) as averageRating,
                count(r.id) as reviewCount
            from ProductReview r
            where r.product.id = :productId
              and r.status = :status
            """)
    ReviewSummaryProjection getReviewSummary(
            @Param("productId")
            UUID productId,

            @Param("status")
            ReviewStatus status
    );
}