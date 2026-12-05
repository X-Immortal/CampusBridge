package com.campusbridge.core.task.enums;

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
