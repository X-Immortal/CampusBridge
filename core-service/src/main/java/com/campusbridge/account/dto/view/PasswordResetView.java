package com.campusbridge.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

public record PasswordResetView(
        @Schema(description = "一次性密码重置凭证，5 分钟内有效", requiredMode = Schema.RequiredMode.REQUIRED)
        String resetToken) {
}
