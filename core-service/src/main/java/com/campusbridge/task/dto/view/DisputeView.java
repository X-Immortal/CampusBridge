package com.campusbridge.task.dto.view;

import com.campusbridge.file.dto.view.FileView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record DisputeView(TaskDisputeView dispute, List<Evidence> images, List<TaskHistoryView> history,
                          List<CompletionSubmissionView> submissions,
                          @Schema(description = "双方累计补证次数，裁决时用于校验是否新增证据")
                          long evidenceVersion) {
    public record Evidence(UUID uploaderId, @Nullable String note, LocalDateTime createdAt, FileView file) {
    }
}
