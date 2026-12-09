package com.campusbridge.core.account;

import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.impl.AuthServiceImpl;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BE01AuthServiceImplTest {
    @Test
    void normalizedDuplicatesAndBlockedNicknamesFailBeforeRegistration() {
        var users = mock(UserMapper.class);
        var service = new AuthServiceImpl(users, null, null, null, null, null, null, null, null,
                new ContentChecker(), null, null);
        var request = new RegisterRequest("  ALICE@EXAMPLE.TEST ", "alice1234", "123456", "代考");
        assertThat(request.email()).isEqualTo("alice@example.test");
        assertThatThrownBy(() -> service.register(request)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("拦截");
        when(users.byEmail(request.email())).thenReturn(new User());
        assertThatThrownBy(() -> service.register(request)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("邮箱已注册");
    }
}
