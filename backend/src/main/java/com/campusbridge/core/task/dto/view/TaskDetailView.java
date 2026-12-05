package com.campusbridge.core.task.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.review.dto.view.ReviewView;

import java.util.List;

@Schema(description = "任务与当前用户可读取的履约详情")
public record TaskDetailView(
        TaskView task,
        CompletionProofView completionProof,
        List<FileView> attachments,
        List<TaskHistoryView> history,
        List<ReviewView> reviews,
        List<FulfillmentView> fulfillments,
        Long selectedFulfillmentId,
        List<CompletionSubmissionView> submissions) {
    public TaskDetailView withTask(TaskView visibleTask) {
        return new TaskDetailView(visibleTask, completionProof, attachments, history, reviews, fulfillments,
                selectedFulfillmentId, submissions);
    }
}
