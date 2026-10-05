package com.shopco.review.application;

import com.shopco.catalog.domain.Product;
import com.shopco.catalog.repository.ProductRepository;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.review.api.CreateReviewRequest;
import com.shopco.review.api.ReviewResponse;
import com.shopco.review.api.ReviewSummaryResponse;
import com.shopco.review.api.UpdateReviewRequest;
import com.shopco.review.domain.ProductReview;
import com.shopco.review.domain.ReviewStatus;
import com.shopco.review.repository.ProductReviewRepository;
import com.shopco.review.repository.ReviewPurchaseRepository;
import com.shopco.review.repository.ReviewSummaryProjection;
import com.shopco.shared.exception.ProductNotFoundException;
import com.shopco.shared.exception.ReviewAlreadyExistsException;
import com.shopco.shared.exception.ReviewNotFoundException;
import com.shopco.shared.exception.ReviewPurchaseRequiredException;
import com.shopco.user.domain.User;
import com.shopco.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class ProductReviewService {

    private final ProductReviewRepository
            reviewRepository;

    private final ReviewPurchaseRepository
            purchaseRepository;

    private final ProductRepository
            productRepository;

    private final UserRepository
            userRepository;

    public ProductReviewService(
            ProductReviewRepository reviewRepository,
            ReviewPurchaseRepository purchaseRepository,
            ProductRepository productRepository,
            UserRepository userRepository
    ) {

        this.reviewRepository =
                reviewRepository;

        this.purchaseRepository =
                purchaseRepository;

        this.productRepository =
                productRepository;

        this.userRepository =
                userRepository;
    }

    @Transactional
    public ReviewResponse create(
            String email,
            UUID productId,
            CreateReviewRequest request
    ) {

        User user =
                getUser(
                        email
                );

        Product product =
                productRepository
                        .findById(
                                productId
                        )
                        .orElseThrow(
                                () ->
                                        new ProductNotFoundException(
                                                productId.toString()
                                        )
                        );

        /*
         * Only one review per customer
         * per product.
         */
        if (reviewRepository
                .existsByUser_IdAndProduct_Id(
                        user.getId(),
                        productId
                )) {

            throw new ReviewAlreadyExistsException();
        }

        /*
         * A review requires a PAID order
         * containing this product.
         */
        List<Order> qualifyingOrders =
                purchaseRepository
                        .findOrdersContainingProduct(
                                user.getId(),
                                productId,
                                OrderStatus.PAID,
                                PageRequest.of(
                                        0,
                                        1,
                                        Sort.by(
                                                Sort.Direction.DESC,
                                                "createdAt"
                                        )
                                )
                        );

        if (qualifyingOrders.isEmpty()) {

            throw new ReviewPurchaseRequiredException();
        }

        Order qualifyingOrder =
                qualifyingOrders.getFirst();

        ProductReview review =
                new ProductReview(
                        product,
                        user,
                        qualifyingOrder,
                        request.rating(),
                        request.title(),
                        request.body()
                );

        ProductReview saved =
                reviewRepository.save(
                        review
                );

        return toResponse(
                saved
        );
    }

    @Transactional(readOnly = true)
    public Page<ReviewResponse> findPublishedReviews(
            UUID productId,
            Pageable pageable
    ) {

        validateProductExists(
                productId
        );

        return reviewRepository
                .findAllByProduct_IdAndStatus(
                        productId,
                        ReviewStatus.PUBLISHED,
                        pageable
                )
                .map(
                        this::toResponse
                );
    }

    /*
     * Storefront review summary.
     *
     * Only PUBLISHED reviews contribute
     * to the public rating.
     */
    @Transactional(readOnly = true)
    public ReviewSummaryResponse getSummary(
            UUID productId
    ) {

        validateProductExists(
                productId
        );

        ReviewSummaryProjection summary =
                reviewRepository
                        .getReviewSummary(
                                productId,
                                ReviewStatus.PUBLISHED
                        );

        long reviewCount =
                summary == null
                        || summary.getReviewCount() == null
                        ? 0L
                        : summary.getReviewCount();

        BigDecimal averageRating;

        if (summary == null
                || summary.getAverageRating() == null) {

            averageRating =
                    BigDecimal.ZERO
                            .setScale(
                                    1,
                                    RoundingMode.HALF_UP
                            );

        } else {

            averageRating =
                    BigDecimal.valueOf(
                                    summary.getAverageRating()
                            )
                            .setScale(
                                    1,
                                    RoundingMode.HALF_UP
                            );
        }

        return new ReviewSummaryResponse(
                productId,
                averageRating,
                reviewCount
        );
    }

    @Transactional
    public ReviewResponse update(
            String email,
            UUID reviewId,
            UpdateReviewRequest request
    ) {

        User user =
                getUser(
                        email
                );

        ProductReview review =
                reviewRepository
                        .findByIdAndUser_Id(
                                reviewId,
                                user.getId()
                        )
                        .orElseThrow(
                                ReviewNotFoundException::new
                        );

        review.update(
                request.rating(),
                request.title(),
                request.body()
        );

        return toResponse(
                review
        );
    }

    @Transactional
    public void delete(
            String email,
            UUID reviewId
    ) {

        User user =
                getUser(
                        email
                );

        ProductReview review =
                reviewRepository
                        .findByIdAndUser_Id(
                                reviewId,
                                user.getId()
                        )
                        .orElseThrow(
                                ReviewNotFoundException::new
                        );

        reviewRepository.delete(
                review
        );
    }

    private User getUser(
            String email
    ) {

        return userRepository
                .findByEmailIgnoreCase(
                        email
                )
                .orElseThrow(
                        () ->
                                new IllegalStateException(
                                        "Authenticated user no longer exists."
                                )
                );
    }

    private void validateProductExists(
            UUID productId
    ) {

        if (!productRepository
                .existsById(
                        productId
                )) {

            throw new ProductNotFoundException(
                    productId.toString()
            );
        }
    }

    private ReviewResponse toResponse(
            ProductReview review
    ) {

        return new ReviewResponse(
                review.getId(),

                review
                        .getProduct()
                        .getId(),

                review
                        .getUser()
                        .getFirstName(),

                review.getRating(),

                review.getTitle(),

                review.getBody(),

                review.isVerifiedPurchase(),

                review.getCreatedAt(),

                review.getUpdatedAt()
        );
    }
}