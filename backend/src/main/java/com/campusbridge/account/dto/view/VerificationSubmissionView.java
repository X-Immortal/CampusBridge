package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.VerificationStatus;
import java.time.LocalDateTime;

public record VerificationSubmissionView(Long id, VerificationStatus status, Long userId,
                                         LocalDateTime createdAt) {
}
