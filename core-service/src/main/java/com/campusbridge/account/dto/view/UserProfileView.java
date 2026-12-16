package com.campusbridge.account.dto.view;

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
        Boolean verified) {
}
