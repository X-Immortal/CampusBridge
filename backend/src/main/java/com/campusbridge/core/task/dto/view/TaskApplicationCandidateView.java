package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.task.enums.ApplicationStatus;

import java.time.LocalDateTime;

public record TaskApplicationCandidateView(
        Long applicationId,
        Long applicantId,
        String nickname,
        String avatarUrl,
        String bio,
        String campus,
        String college,
        CreditLevel creditLevel,
        Integer creditScore,
        String message,
        ApplicationStatus status,
        LocalDateTime createdAt) {

    public record Row(Long applicationId, Long applicantId, String nickname, Long avatarFileId,
                      String bio, String campus, String college, CreditLevel creditLevel, Integer creditScore,
                      String message, ApplicationStatus status, LocalDateTime createdAt) {
        public TaskApplicationCandidateView toView(ApiPaths apiPaths) {
            return new TaskApplicationCandidateView(applicationId, applicantId, nickname,
                    apiPaths.avatar(applicantId, avatarFileId), bio, campus, college, creditLevel, creditScore,
                    message, status, createdAt);
        }
    }
}
