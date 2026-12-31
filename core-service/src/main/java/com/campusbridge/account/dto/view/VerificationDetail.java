package com.campusbridge.account.dto.view;

import com.campusbridge.account.enums.VerificationStatus;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record VerificationDetail(long id, long userId, VerificationStatus status, String realName,
                                 String studentNumber, String school, @Nullable String department, String evidenceUrl,
                                 @Nullable String rejectReason, @Nullable Long reviewerId, LocalDateTime createdAt,
                                 @Nullable LocalDateTime reviewedAt) {
}
