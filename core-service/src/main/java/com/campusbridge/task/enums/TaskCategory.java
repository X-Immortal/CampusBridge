package com.campusbridge.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
@Schema(description = "任务品类")
public enum TaskCategory {
    ERRAND(MatchingMode.DIRECT_ACCEPT),
    AGENCY(MatchingMode.APPLICATION),
    TUTORING(MatchingMode.APPLICATION);

    private final MatchingMode defaultMatchingMode;
}
