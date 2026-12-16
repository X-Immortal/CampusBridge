package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.task.enums.TaskEventType;
import com.campusbridge.task.enums.TaskStatus;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("task_histories")
public class TaskHistory {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private TaskStatus fromStatus;
    private TaskStatus toStatus;
    private Long operatorId;
    private TaskEventType eventType;
    private String note;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private Long negotiationId;
    private LocalDateTime originalDeadline;
    private LocalDateTime newDeadline;
}
