package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.CancellationReason;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@TableName("tasks")
public class Task {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID requesterId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private UUID providerId;
    private LocalDateTime acceptedAt;
    private int termsVersion = 1;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private CancellationReason cancellationReason;
    private String rejectionReason;
    private MatchingMode matchingMode;
    private TaskCategory category;
    private String title;
    private String description;
    private Campus campus;
    private String location;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryLocation;
    private LocalDateTime deadline;
    private LocalDateTime deliveryDeadline;
    private RewardType rewardType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rewardDescription;
    private Integer rewardAmount;
    private String completionStandard;
    private Integer requiresProof;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String routeHint;
    private TaskStatus status;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime deliveryRemindedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime overdueRemindedAt;
    @TableField(fill = FieldFill.INSERT, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    public LocalDateTime cancellationAt() {
        return deliveryDeadline.plusHours(24);
    }

    public void changeDeadline(LocalDateTime deadline) {
        if (!deadline.equals(deliveryDeadline)) {
            deliveryDeadline = deadline;
            termsVersion++;
        }
        deliveryRemindedAt = null;
        overdueRemindedAt = null;
    }

    public boolean participant(UUID user) {
        return user != null && (user.equals(requesterId) || user.equals(providerId));
    }
}
