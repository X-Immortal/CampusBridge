package com.campusbridge.core.review.service;

import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.review.entity.Review;

import java.util.List;

public interface ReviewService {
    Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request);

    List<Review> listReviews(Long taskId);

    List<Review> listReviewsByUser(Long userId);
}
