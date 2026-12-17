package com.campusbridge.discovery.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.review.dto.view.ReviewSummary;
import java.util.List;

public record UserHomepageView(
        Long userId,
        String nickname,
        String avatarUrl,
        String bio,
        Campus campus,
        String college,
        Boolean verified,
        List<String> interestTags,
        List<String> skillTags,
        ReviewSummary reviewSummary,
        long followingCount,
        long followerCount,
        boolean followedByCurrentUser,
        boolean mutualFollow) {
}
