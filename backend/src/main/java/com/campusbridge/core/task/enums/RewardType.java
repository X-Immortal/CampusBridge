package com.campusbridge.core.task.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "任务报酬方式（FREE 无偿，ONLINE 线上支付，OFFLINE 线下协商）")
public enum RewardType {
    FREE, ONLINE, OFFLINE
}
