package com.campusbridge.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "原生客户端认证令牌及其剩余有效秒数")
public record TokenLoginView(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String accessToken,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "900") long expiresIn,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String refreshToken,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long refreshExpiresIn) {
}
