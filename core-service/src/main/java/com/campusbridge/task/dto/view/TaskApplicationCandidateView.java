package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.task.enums.ApplicationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record TaskApplicationCandidateView(
        UUID applicationId,
        UUID applicantId,
        @Nullable String nickname,
        @Nullable String avatarUrl,
        @Nullable String bio,
        @Schema(enumAsRef = true) @Nullable Campus campus,
        @Nullable String college,
        String message,
        ApplicationStatus status,
        LocalDateTime createdAt) {

    public record Row(UUID applicationId, UUID applicantId, @Nullable String nickname, @Nullable UUID avatarFileId,
                      @Nullable String bio, @Nullable Campus campus, @Nullable String college,
                      String message, ApplicationStatus status, LocalDateTime createdAt) {
        public TaskApplicationCandidateView toView(ApiPaths apiPaths) {
            return new TaskApplicationCandidateView(applicationId, applicantId, nickname,
                    apiPaths.avatar(applicantId, avatarFileId), bio, campus, college,
                    message, status, createdAt);
        }
    }
}
