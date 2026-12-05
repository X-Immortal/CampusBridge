package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.file.dto.FileView;
import com.campusbridge.core.task.entity.CompletionProof;
import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.task.entity.TaskHistory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskDetailView {
    private TaskView task;
    private List<TaskApplication> applications;
    private CompletionProof completionProof;
    private List<FileView> attachments;
    private List<TaskHistory> history;
    private List<Review> reviews;
    private List<FulfillmentView> fulfillments;
    private Long selectedFulfillmentId;
    private List<CompletionSubmissionView> submissions;
}
