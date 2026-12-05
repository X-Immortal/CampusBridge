package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.FileView;
import com.campusbridge.core.task.entity.TaskDispute;
import com.campusbridge.core.task.entity.TaskHistory;
import java.time.LocalDateTime;
import java.util.List;

public record DisputeView(TaskDispute dispute, List<Evidence> images, List<TaskHistory> history,
                          List<CompletionSubmissionView> submissions) {
    public record Evidence(long uploaderId, String note, LocalDateTime createdAt, FileView file) {
    }
}
