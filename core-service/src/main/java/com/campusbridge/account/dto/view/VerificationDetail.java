package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.VerificationStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record VerificationDetail(UUID id, UUID userId, VerificationStatus status, String realName,
                                 String studentNumber, String school, @Nullable String department, String evidenceUrl,
                                 @Nullable String rejectReason, @Nullable UUID reviewerId, LocalDateTime createdAt,
                                 @Nullable LocalDateTime reviewedAt) {
}
