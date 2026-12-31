package com.campusbridge.common.web;

import io.swagger.v3.oas.annotations.media.Schema;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
@Schema(description = "接口成功响应")
public record ApiResponse<T extends @Nullable Object>(
        @Schema(allowableValues = "SUCCESS") String code, String message, T data, ResponseMeta meta) {

    public static ApiResponse<@Nullable Void> success() {
        return success(null);
    }

    public static <T extends @Nullable Object> ApiResponse<T> success(T data) {
        return new ApiResponse<>("SUCCESS", "OK", data, ResponseMeta.current());
    }
}
