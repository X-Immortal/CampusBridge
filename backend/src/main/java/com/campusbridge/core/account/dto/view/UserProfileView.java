package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;

import java.util.List;

public record UserProfileView(
        Long userId,
        String nickname,
        String bio,
        String campus,
        String college,
        String avatarUrl,
        String maskedStudentNumber,
        List<String> interestTags,
        List<String> skillTags,
        Boolean verified,
        CreditLevel creditLevel,
        int creditScore) {
}
