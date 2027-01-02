package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("completion_proofs")
public class CompletionProof {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID taskId;
    private String rejectReason;
    private LocalDateTime rejectedAt;
    private UUID submitterId;
    private String description;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime submittedAt;
    private LocalDateTime deliveryDeadline;
    private LocalDateTime confirmationRemindedAt;

    public LocalDateTime confirmationAt() {
        return submittedAt.plusHours(48);
    }
}
