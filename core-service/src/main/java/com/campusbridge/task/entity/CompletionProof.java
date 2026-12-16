package com.campusbridge.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("completion_proofs")
public class CompletionProof {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String rejectReason;
    private LocalDateTime rejectedAt;
    private Long submitterId;
    private String description;
    private LocalDateTime submittedAt;
    private LocalDateTime deliveryDeadline;
    private LocalDateTime confirmationRemindedAt;

    public LocalDateTime confirmationAt() {
        return submittedAt.plusHours(48);
    }
}
