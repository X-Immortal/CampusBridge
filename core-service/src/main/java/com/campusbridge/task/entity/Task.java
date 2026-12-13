package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskCategory;
import com.campusbridge.task.enums.TaskStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("tasks")
public class Task {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Long requesterId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currentFulfillmentId;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private MatchingMode matchingMode;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private TaskCategory category;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String title;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String description;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String campus;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String location;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String deliveryLocation;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime deadline;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime deliveryDeadline;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private RewardType rewardType;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String rewardDescription;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer rewardAmount;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String completionStandard;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer requiresProof;
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String routeHint;
    private TaskStatus status;
    private LocalDateTime openTimeoutRemindedAt;
    @TableField(fill = FieldFill.INSERT, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
