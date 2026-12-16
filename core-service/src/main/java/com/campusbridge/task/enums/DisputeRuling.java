package com.campusbridge.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
@Schema(description = "履约争议裁决结果")
public enum DisputeRuling {
    FAVOR_PROVIDER(TaskStatus.COMPLETED),
    PROVIDER_BREACH(TaskStatus.CANCELLED),
    REQUESTER_BREACH_SETTLED(TaskStatus.COMPLETED),
    REQUESTER_BREACH_REFUNDED(TaskStatus.CANCELLED),
    NO_FAULT_RELEASE(TaskStatus.CANCELLED);

    private final TaskStatus terminalStatus;
}
