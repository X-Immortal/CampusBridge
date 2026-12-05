package com.campusbridge.core.review.service;

import com.campusbridge.core.review.dto.request.CreateReviewRequest;
import com.campusbridge.core.review.dto.view.ReviewView;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.review.dto.view.PublicReputation;
import com.campusbridge.core.review.dto.view.PublicReviewView;
import com.campusbridge.core.review.dto.view.ReviewSummary;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ReviewService {
    Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request);

    List<ReviewView> listReviews(long taskId, long viewer);

    List<ReviewView> forFulfillment(long fulfillmentId);

    PagedResult<PublicReviewView> publicReviews(long userId, int page, int size);

    ReviewSummary publicSummary(long userId);

    Map<Long, PublicReputation> publicReputations(Set<Long> userIds);
}
