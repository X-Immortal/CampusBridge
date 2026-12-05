package com.campusbridge.core.task.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.task.enums.RewardType;
import com.campusbridge.core.task.enums.MatchingMode;
import com.campusbridge.core.task.enums.TaskCategory;
import com.campusbridge.core.task.enums.TaskStatus;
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
    private Long requesterId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long currentFulfillmentId;
    private Long sourceTaskId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private MatchingMode matchingMode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private TaskCategory category;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String title;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String campus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String location;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryLocation;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime deadline;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private RewardType rewardType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rewardDescription;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer rewardAmount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String completionStandard;
    private Integer requiresProof;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String routeHint;
    private TaskStatus status;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
