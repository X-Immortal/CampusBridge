package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.VerificationStatus;

import java.time.LocalDateTime;

public record VerificationReviewView(Long id, VerificationStatus status, Long reviewerId, LocalDateTime reviewedAt) {
}
