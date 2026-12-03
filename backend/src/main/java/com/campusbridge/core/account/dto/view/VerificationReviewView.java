package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.VerificationStatus;

import java.time.LocalDateTime;

public record VerificationReviewView(Long id, VerificationStatus status, Long reviewerId, LocalDateTime reviewedAt) {
}
