package com.campusbridge.review.service;

import com.campusbridge.common.page.PagedResult;
import com.campusbridge.review.dto.request.CreateReviewRequest;
import com.campusbridge.review.dto.view.PublicReputation;
import com.campusbridge.review.dto.view.PublicReviewView;
import com.campusbridge.review.dto.view.ReviewSummary;
import com.campusbridge.review.dto.view.ReviewView;
import com.campusbridge.review.entity.Review;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface ReviewService {
    Review createReview(UUID reviewerId, UUID taskId, CreateReviewRequest request);

    List<ReviewView> listReviews(UUID taskId, UUID viewer);

    PagedResult<PublicReviewView> publicReviews(UUID userId, int page, int size);

    ReviewSummary publicSummary(UUID userId);

    Map<UUID, PublicReputation> publicReputations(Set<UUID> userIds);
}
