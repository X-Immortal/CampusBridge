package com.campusbridge.core.discovery.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.review.dto.view.ReviewSummary;

import java.util.List;

public record UserHomepageView(
        Long userId,
        String nickname,
        String avatarUrl,
        String bio,
        String campus,
        String college,
        Boolean verified,
        CreditLevel creditLevel,
        int creditScore,
        List<String> interestTags,
        List<String> skillTags,
        ReviewSummary reviewSummary,
        long followingCount,
        long followerCount,
        boolean followedByCurrentUser,
        boolean mutualFollow) {
}
