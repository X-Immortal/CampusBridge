package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.view.FileView;
import com.campusbridge.core.review.dto.view.ReviewView;

import java.util.List;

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
