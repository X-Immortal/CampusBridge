package com.campusbridge.review.dto.view;

import java.util.UUID;

public record PublicReputation(UUID userId, boolean verified,
                               RatingSummary reviewSummary) {
}
