package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.task.enums.ApplicationStatus;
import java.time.LocalDateTime;

public record TaskApplicationCandidateView(
        Long applicationId,
        Long applicantId,
        String nickname,
        String avatarUrl,
        String bio,
        Campus campus,
        String college,
        String message,
        ApplicationStatus status,
        LocalDateTime createdAt) {

    public record Row(Long applicationId, Long applicantId, String nickname, Long avatarFileId,
                      String bio, Campus campus, String college,
                      String message, ApplicationStatus status, LocalDateTime createdAt) {
        public TaskApplicationCandidateView toView(ApiPaths apiPaths) {
            return new TaskApplicationCandidateView(applicationId, applicantId, nickname,
                    apiPaths.avatar(applicantId, avatarFileId), bio, campus, college,
                    message, status, createdAt);
        }
    }
}
