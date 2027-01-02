package com.campusbridge.account.dto.view;

import com.campusbridge.common.enums.Campus;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record PublicUserProfile(UUID userId, String nickname, @Nullable String avatarUrl, @Nullable String bio,
                                @Nullable Campus campus, @Nullable String college, List<String> interestTags,
                                List<String> skillTags) {
}
