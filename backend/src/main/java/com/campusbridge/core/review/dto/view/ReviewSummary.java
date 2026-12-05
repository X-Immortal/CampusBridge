package com.campusbridge.core.review.dto.view;

public record ReviewSummary(double averageRating, long requesterCompletedCount, double requesterPositiveRate,
                            long providerCompletedCount, double providerPositiveRate) {
}
