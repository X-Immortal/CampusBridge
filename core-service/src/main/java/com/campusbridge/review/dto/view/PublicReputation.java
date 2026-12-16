package com.campusbridge.review.dto.view;

public record PublicReputation(long userId, boolean verified,
                               RatingSummary reviewSummary) {
}
