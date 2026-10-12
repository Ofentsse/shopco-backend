package com.shopco.review.repository;

public interface ReviewSummaryProjection {

    Double getAverageRating();

    Long getReviewCount();
}