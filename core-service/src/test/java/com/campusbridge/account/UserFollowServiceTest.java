package com.campusbridge.account;

import com.campusbridge.account.mapper.UserFollowMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.account.service.impl.UserFollowServiceImpl;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.web.ApiPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;

import static com.campusbridge.support.BusinessAssertions.assertRejected;
import static com.campusbridge.support.TestIds.uid;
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
        assertRejected(ErrorCode.INVALID_REQUEST, () -> service.follow(uid(11), uid(11)));

        verifyNoInteractions(users, follows, events);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = 0)
    void rejectsMissingAndDisabledTargets(Integer enabled) {
        when(users.enabledForShare(uid(17))).thenReturn(enabled);

        assertRejected(ErrorCode.USER_NOT_FOUND, () -> service.follow(uid(11), uid(17)));

        verifyNoInteractions(follows, events);
    }
}
