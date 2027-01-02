package com.campusbridge.account.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.account.enums.VerificationStatus;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("campus_verifications")
public class CampusVerification {
    @TableId(type = IdType.INPUT)
    private UUID id;
    private UUID userId;
    private String realNameCipher;
    private String studentNumberCipher;
    private String studentNumberHash;
    private String school;
    private String department;
    @JsonIgnore
    private UUID evidenceFileId;
    private VerificationStatus status;
    private UUID reviewerId;
    private String rejectReason;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}
