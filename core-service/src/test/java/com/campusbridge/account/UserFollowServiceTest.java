package com.campusbridge.account;

import com.campusbridge.account.mapper.UserFollowMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.account.service.impl.UserFollowServiceImpl;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserFollowServiceTest {
    private final UserFollowMapper follows = mock(UserFollowMapper.class);
    private final UserMapper users = mock(UserMapper.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final UserFollowServiceImpl service =
            new UserFollowServiceImpl(follows, users, mock(AccountReadService.class), events, new ApiPaths(""));

    @Test
    void rejectsFollowingOneselfBeforeLookingUpTheAccount() {
        assertThatThrownBy(() -> service.follow(11L, 11L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));

        verifyNoInteractions(users, follows, events);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 0)
    void rejectsMissingAndDisabledTargets(Integer enabled) {
        when(users.enabledForShare(17L)).thenReturn(enabled);

        assertThatThrownBy(() -> service.follow(11L, 17L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_FOUND));

        verifyNoInteractions(follows, events);
    }
}
