package com.campusbridge.task.dto.view;

import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

@Schema(description = "公开主页上的任务摘要")
public record PublicTaskSummary(
        UUID id,
        String title,
        @Schema(description = "任务描述前 120 个字符，超出时追加 ...") String summary,
        TaskCategory category,
        MatchingMode matchingMode,
        TaskStatus status,
        RewardType rewardType,
        @Schema(description = "线上支付报酬金额（元）") @Nullable Integer rewardAmount,
        @Nullable String rewardDescription,
        Campus campus,
        String location,
        @Nullable String deliveryLocation,
        LocalDateTime deadline,
        LocalDateTime deliveryDeadline,
        LocalDateTime createdAt) {

    private static final int SUMMARY_LENGTH = 120;

    public static PublicTaskSummary from(Task task) {
        String description = task.getDescription();
        String summary = description.codePointCount(0, description.length()) > SUMMARY_LENGTH
                ? description.substring(0, description.offsetByCodePoints(0, SUMMARY_LENGTH)) + "..." : description;
        return new PublicTaskSummary(task.getId(), task.getTitle(), summary,
                task.getCategory(), task.getMatchingMode(), task.getStatus().publicStatus(),
                task.getRewardType(), task.getRewardAmount(), task.getRewardDescription(), task.getCampus(),
                task.getLocation(), task.getDeliveryLocation(), task.getDeadline(), task.getDeliveryDeadline(),
                task.getCreatedAt());
    }
}
