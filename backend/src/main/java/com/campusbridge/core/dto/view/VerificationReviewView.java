package com.campusbridge.core.dto.view;

import com.campusbridge.core.enums.VerificationStatus;

import java.time.LocalDateTime;

public record VerificationReviewView(Long id, VerificationStatus status, Long reviewerId, LocalDateTime reviewedAt) {
}
