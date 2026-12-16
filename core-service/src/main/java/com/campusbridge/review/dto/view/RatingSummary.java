package com.campusbridge.review.dto.view;

import com.campusbridge.task.dto.view.BreachCounts;

public record RatingSummary(double averageRating, long requesterCompletedCount, double requesterPositiveRate,
                            long providerCompletedCount, double providerPositiveRate,
                            long requesterReviewCount, long providerReviewCount) {
    public ReviewSummary withBreaches(BreachCounts breaches) {
        return new ReviewSummary(averageRating, requesterCompletedCount, requesterPositiveRate,
                providerCompletedCount, providerPositiveRate, requesterReviewCount, providerReviewCount,
                breaches.requester(), breaches.provider());
    }
}
