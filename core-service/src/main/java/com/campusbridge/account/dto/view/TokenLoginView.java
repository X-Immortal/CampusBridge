package com.campusbridge.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "原生客户端认证令牌及其剩余有效秒数")
public record TokenLoginView(
        String accessToken,
        @Schema(example = "900") long expiresIn,
        String refreshToken,
        long refreshExpiresIn) {
}
