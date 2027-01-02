package com.campusbridge.account.dto.view;

import com.campusbridge.common.enums.Campus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record UserProfileView(
        UUID userId,
        String nickname,
        @Nullable String bio,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Nullable String college,
        @Nullable String avatarUrl,
        @Nullable String maskedStudentNumber,
        List<String> interestTags,
        List<String> skillTags,
        Boolean verified) {
}
