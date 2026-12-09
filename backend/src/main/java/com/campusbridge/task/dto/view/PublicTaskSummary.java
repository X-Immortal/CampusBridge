package com.campusbridge.task.dto.view;

import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record PublicTaskSummary(long id, String title, TaskCategory category, TaskStatus status, RewardType rewardType,
                                LocalDateTime deadline) {
    public static PublicTaskSummary from(Task task) {
        return new PublicTaskSummary(task.getId(), task.getTitle(), task.getCategory(), task.getStatus(),
                task.getRewardType(), task.getDeadline());
    }
}
