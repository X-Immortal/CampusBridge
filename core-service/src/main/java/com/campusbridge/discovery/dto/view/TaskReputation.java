package com.campusbridge.discovery.dto.view;

import com.campusbridge.review.dto.view.PublicReputation;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TaskReputation(UUID userId, boolean verified, long completedCount, double positiveRate,
                             long reviewCount) {
    public static @Nullable TaskReputation requester(@Nullable PublicReputation profile) {
        if (profile == null) {
            return null;
        }
        var summary = profile.reviewSummary();
        return new TaskReputation(profile.userId(), profile.verified(), summary.requesterCompletedCount(),
                summary.requesterPositiveRate(), summary.requesterReviewCount());
    }

    public static @Nullable TaskReputation provider(@Nullable PublicReputation profile) {
        if (profile == null) {
            return null;
        }
        var summary = profile.reviewSummary();
        return new TaskReputation(profile.userId(), profile.verified(), summary.providerCompletedCount(),
                summary.providerPositiveRate(), summary.providerReviewCount());
    }
}
