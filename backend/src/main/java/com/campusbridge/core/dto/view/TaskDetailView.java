package com.campusbridge.core.dto.view;

import com.campusbridge.core.file.FileView;
import com.campusbridge.core.entity.CompletionProof;
import com.campusbridge.core.entity.Review;
import com.campusbridge.core.entity.TaskApplication;
import com.campusbridge.core.entity.TaskHistory;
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
}
