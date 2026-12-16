package com.campusbridge.discovery.dto.view;

import com.campusbridge.review.dto.view.PublicReputation;

public record TaskReputation(long userId, boolean verified, long completedCount, double positiveRate,
                             long reviewCount) {
    public static TaskReputation requester(PublicReputation profile) {
        if (profile == null) {
            return null;
        }
        var summary = profile.reviewSummary();
        return new TaskReputation(profile.userId(), profile.verified(), summary.requesterCompletedCount(),
                summary.requesterPositiveRate(), summary.requesterReviewCount());
    }

    public static TaskReputation provider(PublicReputation profile) {
        if (profile == null) {
            return null;
        }
        var summary = profile.reviewSummary();
        return new TaskReputation(profile.userId(), profile.verified(), summary.providerCompletedCount(),
                summary.providerPositiveRate(), summary.providerReviewCount());
    }
}
