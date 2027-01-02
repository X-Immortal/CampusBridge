package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.VerificationStatus;
import java.time.LocalDateTime;
import java.util.UUID;

public record VerificationReviewView(UUID id, VerificationStatus status, UUID reviewerId, LocalDateTime reviewedAt) {
}
