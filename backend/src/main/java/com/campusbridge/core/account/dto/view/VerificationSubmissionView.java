package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.VerificationStatus;
import java.time.LocalDateTime;

public record VerificationSubmissionView(Long id, VerificationStatus status, Long userId, LocalDateTime createdAt,
                                         LocalDateTime reviewedAt) {
}
