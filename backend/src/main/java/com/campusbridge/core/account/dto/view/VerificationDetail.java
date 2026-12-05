package com.campusbridge.core.account.dto.view;

import com.campusbridge.core.account.enums.VerificationStatus;
import java.time.LocalDateTime;

public record VerificationDetail(long id, long userId, VerificationStatus status, String realName,
                                 String studentNumber, String school, String department, String evidenceUrl,
                                 String rejectReason, Long reviewerId, LocalDateTime createdAt,
                                 LocalDateTime reviewedAt) {
}
