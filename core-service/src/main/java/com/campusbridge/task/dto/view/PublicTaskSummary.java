package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "公开主页上的任务摘要")
public record PublicTaskSummary(
        long id,
        String title,
        TaskCategory category,
        TaskStatus status,
        RewardType rewardType,
        @Schema(description = "线上支付报酬金额（元）") Integer rewardAmount,
        String rewardDescription,
        Campus campus,
        String location,
        LocalDateTime deadline,
        LocalDateTime deliveryDeadline,
        LocalDateTime createdAt) {

    public static PublicTaskSummary from(Task task) {
        return new PublicTaskSummary(task.getId(), task.getTitle(), task.getCategory(), task.getStatus().publicStatus(),
                task.getRewardType(), task.getRewardAmount(), task.getRewardDescription(), task.getCampus(),
                task.getLocation(), task.getDeadline(), task.getDeliveryDeadline(), task.getCreatedAt());
    }
}
