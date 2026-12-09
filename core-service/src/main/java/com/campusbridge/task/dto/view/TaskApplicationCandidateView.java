package com.campusbridge.task.dto.view;

import com.campusbridge.common.web.ApiPaths;
import com.campusbridge.credit.enums.CreditLevel;
import com.campusbridge.task.enums.ApplicationStatus;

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
