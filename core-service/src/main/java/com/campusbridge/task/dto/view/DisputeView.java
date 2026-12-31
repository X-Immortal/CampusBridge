package com.campusbridge.task.dto.view;

import com.campusbridge.file.dto.view.FileView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record DisputeView(TaskDisputeView dispute, List<Evidence> images, List<TaskHistoryView> history,
                          List<CompletionSubmissionView> submissions,
                          @Schema(description = "最新补证的任务历史编号，无补证为 0")
                          long latestEvidenceId) {
    public record Evidence(long uploaderId, @Nullable String note, LocalDateTime createdAt, FileView file) {
    }
}
