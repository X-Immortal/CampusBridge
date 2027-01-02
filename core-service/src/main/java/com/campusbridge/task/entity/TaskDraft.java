package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.common.enums.Campus;
import com.campusbridge.task.enums.RewardType;
import com.campusbridge.task.enums.MatchingMode;
import com.campusbridge.task.enums.TaskCategory;
import java.util.UUID;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("task_drafts")
public class TaskDraft {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID requesterId;
    private int draftVersion = 1;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private MatchingMode matchingMode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private TaskCategory category;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String title;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Campus campus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String location;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String deliveryLocation;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime deadline;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime deliveryDeadline;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private RewardType rewardType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rewardDescription;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer rewardAmount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String completionStandard;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean requiresProof;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String routeHint;
    @TableField(fill = FieldFill.INSERT, updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime createdAt;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
