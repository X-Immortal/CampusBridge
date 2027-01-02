package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.review.dto.view.ReviewSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UserHomepageView(
        UUID userId,
        String nickname,
        @Nullable String avatarUrl,
        @Nullable String bio,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Nullable String college,
        Boolean verified,
        List<String> interestTags,
        List<String> skillTags,
        ReviewSummary reviewSummary,
        long followingCount,
        long followerCount,
        boolean followedByCurrentUser,
        boolean mutualFollow) {
}
