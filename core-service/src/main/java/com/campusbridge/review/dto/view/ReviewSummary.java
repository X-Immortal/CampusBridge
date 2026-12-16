package com.campusbridge.review.dto.view;

public record ReviewSummary(double averageRating, long requesterCompletedCount, double requesterPositiveRate,
                            long providerCompletedCount, double providerPositiveRate,
                            long requesterReviewCount, long providerReviewCount,
                            long requesterBreachCount, long providerBreachCount) {
}
