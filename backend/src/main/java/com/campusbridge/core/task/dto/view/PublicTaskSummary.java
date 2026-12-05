package com.campusbridge.core.task.dto.view;

import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
import java.time.LocalDateTime;

public record PublicTaskSummary(long id, String title, TaskCategory category, TaskStatus status, RewardType rewardType,
                                LocalDateTime deadline) {
}
