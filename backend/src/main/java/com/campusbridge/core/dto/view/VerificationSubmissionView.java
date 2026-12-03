package com.campusbridge.core.dto.view;

import com.campusbridge.core.enums.EmailDeliveryStatus;
import com.campusbridge.core.enums.VerificationMethod;
import com.campusbridge.core.enums.VerificationStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;

public record VerificationSubmissionView(Long id, VerificationStatus status, Long userId, VerificationMethod method,
        LocalDateTime createdAt, LocalDateTime reviewedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) String campusEmail,
        @JsonInclude(JsonInclude.Include.NON_NULL) EmailDeliveryStatus emailDelivery,
        @JsonInclude(JsonInclude.Include.NON_NULL) String debugCode) {
}
