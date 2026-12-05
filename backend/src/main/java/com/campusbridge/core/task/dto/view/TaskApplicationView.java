package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.task.enums.ApplicationStatus;
import java.time.LocalDateTime;

public record TaskApplicationView(Long id, Long taskId, Long applicantId, String message,
        ApplicationStatus status, LocalDateTime createdAt, LocalDateTime handledAt) {
    public static TaskApplicationView from(TaskApplication row) {
        return new TaskApplicationView(row.getId(), row.getTaskId(), row.getApplicantId(), row.getMessage(),
                row.getStatus(), row.getCreatedAt(), row.getHandledAt());
    }
}
