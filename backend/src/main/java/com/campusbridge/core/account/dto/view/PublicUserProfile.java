package com.campusbridge.core.account.dto.view;

import java.util.List;

public record PublicUserProfile(Long userId, String nickname, String avatarUrl, String bio, String campus,
                                String college, List<String> interestTags, List<String> skillTags) {
}
