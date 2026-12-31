package com.campusbridge.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Schema(description = "单个字段的校验问题")
public record ValidationError(@Nullable String field, String message) {
}
