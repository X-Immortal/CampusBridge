package com.campusbridge.review.service;

import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.dto.view.ReviewView;
import com.campusbridge.review.entity.Review;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.review.dto.view.PublicReviewView;
import com.campusbridge.review.dto.view.ReviewSummary;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface ReviewService {
    Review createReview(Long reviewerId, Long taskId, CreateReviewRequest request);

    List<ReviewView> listReviews(long taskId, long viewer, Long fulfillmentId);

    PagedResult<PublicReviewView> publicReviews(long userId, int page, int size);

    ReviewSummary publicSummary(long userId);

    Map<Long, PublicReputation> publicReputations(Set<Long> userIds);
}
