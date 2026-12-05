package com.campusbridge.core.account.dto.view;

import io.swagger.v3.oas.annotations.media.Schema;
import com.campusbridge.core.account.enums.UserRole;

@Schema(description = "登录成功后的账号摘要和访问令牌")
public record LoginView(long userId, String nickname, UserRole role, boolean verified, String accessToken) {
}
