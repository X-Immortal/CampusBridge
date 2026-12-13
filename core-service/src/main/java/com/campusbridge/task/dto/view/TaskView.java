package com.campusbridge.task.dto.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.task.entity.Task;
import com.campusbridge.task.enums.FulfillmentStatus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;

import java.time.LocalDateTime;

@Schema(description = "任务摘要及当前履约信息")
public record TaskView(
        Long id,
        Long requesterId,
        Long providerId,
        Long currentFulfillmentId,
        String requesterName,
        String providerName,
        TaskCategory category,
        MatchingMode matchingMode,
        String title,
        String description,
        String campus,
        String location,
        String deliveryLocation,
        LocalDateTime deadline,
        LocalDateTime deliveryDeadline,
        RewardType rewardType,
        String rewardDescription,
        @Schema(description = "线上支付报酬金额（元）") Integer rewardAmount,
        String completionStandard,
        Boolean requiresProof,
        String routeHint,
        TaskStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "仅本人发布列表返回的当前履约状态") FulfillmentStatus fulfillmentStatus,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "仅本人发布列表返回的有效待选人数") Integer candidateCount) {

    public static TaskView from(Task entity) {
        if (entity == null) {
            return null;
        }
        return new TaskView(entity.getId(), entity.getRequesterId(), null, entity.getCurrentFulfillmentId(),
                null, null, entity.getCategory(), entity.getMatchingMode(),
                entity.getTitle(), entity.getDescription(), entity.getCampus(), entity.getLocation(),
                entity.getDeliveryLocation(), entity.getDeadline(), entity.getDeliveryDeadline(),
                entity.getRewardType(),
                entity.getRewardDescription(),
                entity.getRewardAmount(), entity.getCompletionStandard(),
                Integer.valueOf(1).equals(entity.getRequiresProof()), entity.getRouteHint(), entity.getStatus(),
                entity.getCreatedAt(), entity.getUpdatedAt(), null, null);
    }

    public TaskView withoutPrivateDeliveryDetails() {
        return new TaskView(id, requesterId, null, currentFulfillmentId,
                requesterName, null, category, matchingMode, title, description, campus, location, deliveryLocation,
                deadline, deliveryDeadline, rewardType, rewardDescription, rewardAmount, completionStandard,
                requiresProof, null,
                status, createdAt, updatedAt, null, null);
    }
}
