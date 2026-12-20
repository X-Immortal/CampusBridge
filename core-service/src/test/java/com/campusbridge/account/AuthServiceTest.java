package com.campusbridge.account;

import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.impl.AuthServiceImpl;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    @Test
    void normalizedDuplicatesAndBlockedNicknamesFailBeforeRegistration() {
        var users = mock(UserMapper.class);
        var service = new AuthServiceImpl(users, null, null, null, null, null, null, null, null,
                new ContentChecker(), null, null);
        var request = new RegisterRequest("  ALICE@EXAMPLE.TEST ", "alice1234", "123456", "代考");
        assertThat(request.email()).isEqualTo("alice@example.test");
        assertThatThrownBy(() -> service.register(request))
                .isInstanceOfSatisfying(BusinessException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTENT_BLOCKED);
                    assertThat(error).hasMessage("内容不符合平台规定，请修改后再提交");
                });
        when(users.byEmail(request.email())).thenReturn(new User());
        assertThatThrownBy(() -> service.register(request)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("邮箱已注册");
    }
}
