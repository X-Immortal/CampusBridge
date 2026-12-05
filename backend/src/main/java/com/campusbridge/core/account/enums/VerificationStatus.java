package com.campusbridge.core.account.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "实名认证审核状态")
public enum VerificationStatus {
    PENDING, VERIFIED, REJECTED;

    public boolean blocksResubmission() {
        return this == PENDING || this == VERIFIED;
    }
}
