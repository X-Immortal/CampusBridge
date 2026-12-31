package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.TaskApplication;
import com.campusbridge.task.enums.ApplicationStatus;
import java.time.LocalDateTime;
import org.jspecify.annotations.Nullable;

public record TaskApplicationView(Long id, Long taskId, Long applicantId, String message,
        int termsVersion,
        ApplicationStatus status, LocalDateTime createdAt, @Nullable LocalDateTime handledAt) {
    public static TaskApplicationView from(TaskApplication row) {
        return new TaskApplicationView(row.getId(), row.getTaskId(), row.getApplicantId(), row.getMessage(),
                row.getTermsVersion(), row.getStatus(), row.getCreatedAt(), row.getHandledAt());
    }
}
