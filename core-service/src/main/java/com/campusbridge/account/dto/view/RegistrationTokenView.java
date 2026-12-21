package com.campusbridge.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

public record RegistrationTokenView(
        @Schema(description = "一次性注册凭证，5 分钟内有效", requiredMode = Schema.RequiredMode.REQUIRED)
        String registrationToken) {
}
