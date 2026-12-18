package com.campusbridge.task.dto.view;

import com.campusbridge.file.dto.view.FileView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

public record DisputeView(TaskDisputeView dispute, List<Evidence> images, List<TaskHistoryView> history,
                          List<CompletionSubmissionView> submissions,
                          @Schema(description = "最新补证的任务历史编号，无补证为 0", requiredMode = Schema.RequiredMode.REQUIRED)
                          long latestEvidenceId) {
    public record Evidence(long uploaderId, String note, LocalDateTime createdAt, FileView file) {
    }
}
