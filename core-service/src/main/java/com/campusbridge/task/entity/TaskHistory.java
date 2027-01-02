package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("task_histories")
public class TaskHistory {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID taskId;
    private TaskStatus fromStatus;
    private TaskStatus toStatus;
    private UUID operatorId;
    private TaskEventType eventType;
    private String note;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private UUID negotiationId;
    private LocalDateTime originalDeadline;
    private LocalDateTime newDeadline;
}
