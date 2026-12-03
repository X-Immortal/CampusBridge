package com.campusbridge.core.task.service;

import com.campusbridge.core.review.entity.Review;
import com.campusbridge.core.task.entity.Task;
import com.campusbridge.core.task.entity.TaskApplication;
import com.campusbridge.core.task.enums.TaskStatus;

public interface TaskNotificationService {
    void notifyTaskApplicationCreated(
            Task task,
            TaskApplication application,
            Long operatorId);

    void notifyTaskApplicationAccepted(
            Task task,
            TaskApplication application,
            Long operatorId);

    void notifyTaskApplicationRejected(
            Task task,
            TaskApplication application,
            Long operatorId);

    void notifyTaskApplicationWithdrawn(
            Task task,
            TaskApplication application,
            Long operatorId);

    void notifyTaskReviewCreated(
            Task task,
            Review review,
            Long operatorId);

    void notifyTaskStatusChanged(
            Task task,
            TaskStatus toStatus,
            Long operatorId,
            String reason);

    void notifyOpenTaskTimeoutReminder(Task task);

    void notifyTaskConfirmationReminder(Task task);
}
