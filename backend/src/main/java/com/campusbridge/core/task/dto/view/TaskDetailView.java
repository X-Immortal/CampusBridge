package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.FileView;
import com.campusbridge.core.review.dto.view.ReviewView;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskDetailView {
    private TaskView task;
    private CompletionProofView completionProof;
    private List<FileView> attachments;
    private List<TaskHistoryView> history;
    private List<ReviewView> reviews;
    private List<FulfillmentView> fulfillments;
    private Long selectedFulfillmentId;
    private List<CompletionSubmissionView> submissions;
}
