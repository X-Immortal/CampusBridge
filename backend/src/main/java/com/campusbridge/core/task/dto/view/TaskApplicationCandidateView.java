package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.task.enums.ApplicationStatus;
import com.campusbridge.core.review.dto.view.ReviewSummary;

import java.time.LocalDateTime;

public record TaskApplicationCandidateView(
        Long applicationId,
        Long applicantId,
        String nickname,
        String avatarUrl,
        String bio,
        String campus,
        String college,
        Boolean verified,
        CreditLevel creditLevel,
        Integer creditScore,
        ReviewSummary reviewSummary,
        String message,
        ApplicationStatus status,
        LocalDateTime createdAt) {
    public TaskApplicationCandidateView withReputation(boolean verified, ReviewSummary summary) {
        return new TaskApplicationCandidateView(applicationId, applicantId, nickname, avatarUrl, bio, campus, college,
                verified, creditLevel, creditScore, summary, message, status, createdAt);
    }
}
