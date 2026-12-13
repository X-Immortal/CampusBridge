package com.campusbridge.task.dto.view;

import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskNextAction;
import com.campusbridge.task.enums.TaskOverviewRole;
import com.campusbridge.task.enums.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "当前账号参与的任务及下一步操作")
public record TaskOverviewItem(
        long taskId, String title, TaskOverviewRole myRole, TaskStatus taskStatus,
        Long fulfillmentId, FulfillmentStatus fulfillmentStatus, Long peerId, String peerName,
        TaskNextAction nextAction, int candidateCount, LocalDateTime deadline,
        LocalDateTime submittedAt, LocalDateTime confirmationTimeoutRemindedAt,
        @Schema(description = "选人、答复、交付或自动验收时间") LocalDateTime dueAt,
        LocalDateTime updatedAt, RewardType rewardType, Integer rewardAmount, String rewardDescription,
        Long disputeId, LocalDateTime deliveryDeadline) {
}
