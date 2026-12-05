package com.campusbridge.core.account.enums;

public enum VerificationStatus {
    PENDING, VERIFIED, REJECTED;

    public boolean blocksResubmission() {
        return this == PENDING || this == VERIFIED;
    }
}
