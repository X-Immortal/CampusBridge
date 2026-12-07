package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.view.FileView;
import java.time.LocalDateTime;
import java.util.List;

public record DisputeView(TaskDisputeView dispute, List<Evidence> images, List<FulfillmentHistoryView> history,
                          List<CompletionSubmissionView> submissions) {
    public record Evidence(long uploaderId, String note, LocalDateTime createdAt, FileView file) {
    }
}
