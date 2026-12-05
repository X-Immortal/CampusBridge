package com.campusbridge.core.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "单个字段的校验问题")
public record ValidationError(String field, String message) {
}
