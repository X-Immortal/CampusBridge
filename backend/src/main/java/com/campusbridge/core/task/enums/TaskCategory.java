package com.campusbridge.core.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务品类")
public enum TaskCategory {
    ERRAND(MatchingMode.DIRECT_ACCEPT),
    AGENCY(MatchingMode.APPLICATION),
    TUTORING(MatchingMode.APPLICATION);

    private final MatchingMode defaultMatchingMode;

    TaskCategory(MatchingMode defaultMatchingMode) {
        this.defaultMatchingMode = defaultMatchingMode;
    }

    public MatchingMode defaultMatchingMode() {
        return defaultMatchingMode;
    }
}
