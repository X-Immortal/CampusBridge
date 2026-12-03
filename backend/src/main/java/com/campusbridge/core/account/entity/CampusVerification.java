package com.campusbridge.core.account.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.campusbridge.core.account.enums.VerificationMethod;
import com.campusbridge.core.account.enums.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("campus_verifications")
public class CampusVerification {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private VerificationMethod method;
    private String realNameCipher;
    private String studentNumberCipher;
    private String studentNumberHash;
    private String school;
    private String department;
    @JsonIgnore
    private Long evidenceFileId;
    @JsonIgnore
    private String emailEvidence;
    @TableField(exist = false)
    private String evidenceUrl;
    private VerificationStatus status;
    private Long reviewerId;
    private String rejectReason;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}
