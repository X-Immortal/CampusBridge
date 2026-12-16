package com.campusbridge.governance.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "举报处罚等级")
public enum Severity {
    MODERATE, SEVERE;

    public boolean allowsAccountDisable() {
        return this == SEVERE;
    }
}
