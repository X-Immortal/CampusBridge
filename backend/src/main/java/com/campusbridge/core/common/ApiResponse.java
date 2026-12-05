package com.campusbridge.core.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "接口成功响应")
public record ApiResponse<T>(String code, String message, T data, ResponseMeta meta) {
    public static ApiResponse<Void> success() {
        return success(null);
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>("SUCCESS", "OK", data, ResponseMeta.current());
    }
}
