package com.campusbridge.account.dto.view;

import com.campusbridge.common.enums.Campus;
import java.util.List;

public record PublicUserProfile(Long userId, String nickname, String avatarUrl, String bio, Campus campus,
                                String college, List<String> interestTags, List<String> skillTags) {
}
