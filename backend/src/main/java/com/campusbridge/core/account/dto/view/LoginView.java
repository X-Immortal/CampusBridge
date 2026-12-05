package com.campusbridge.core.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "登录与续期签发的访问令牌及其有效秒数")
public record LoginView(String accessToken, long expiresIn) {
}
