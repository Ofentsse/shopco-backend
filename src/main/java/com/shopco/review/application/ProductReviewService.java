package com.shopco.review.application;

import com.shopco.catalog.domain.Product;
import com.shopco.catalog.repository.ProductRepository;
import com.shopco.order.domain.Order;
import com.shopco.order.domain.OrderStatus;
import com.shopco.review.api.CreateReviewRequest;
import com.shopco.review.api.ReviewResponse;
import com.shopco.review.api.UpdateReviewRequest;
import com.shopco.review.domain.ProductReview;
import com.shopco.review.domain.ReviewStatus;
import com.shopco.review.repository.ProductReviewRepository;
import com.shopco.review.repository.ReviewPurchaseRepository;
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
         * One review per customer per product.
         */
        if (reviewRepository
                .existsByUser_IdAndProduct_Id(
                        user.getId(),
                        productId
                )) {

            throw new ReviewAlreadyExistsException();
        }

        /*
         * The customer must have a PAID order
         * containing this product.
         *
         * We select the most recent qualifying order.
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

        /*
         * Return 404 when the product itself
         * does not exist.
         */
        if (!productRepository
                .existsById(
                        productId
                )) {

            throw new ProductNotFoundException(
                    productId.toString()
            );
        }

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

        /*
         * Ownership is enforced directly
         * by the repository query.
         *
         * A customer cannot edit another
         * customer's review.
         */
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

        /*
         * No explicit save is required.
         *
         * The entity is managed inside the
         * transaction and Hibernate dirty
         * checking persists the changes.
         */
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

        /*
         * Ownership is enforced here as well.
         */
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