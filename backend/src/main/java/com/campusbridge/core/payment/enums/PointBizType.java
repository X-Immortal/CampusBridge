package com.campusbridge.core.payment.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "积分流水关联的业务类型")
public enum PointBizType {
    VERIFICATION, CHECK_IN, TASK
}
