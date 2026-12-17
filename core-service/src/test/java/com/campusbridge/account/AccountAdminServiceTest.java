package com.campusbridge.account;

import com.campusbridge.account.dto.request.DisableAccountRequest;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.event.AccountSessionsInvalidated;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.service.impl.AccountAdminServiceImpl;
import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import com.campusbridge.common.web.ApiPaths;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class AccountAdminServiceTest {
    private static final long USER_ID = 11L;

    private final UserMapper users = mock(UserMapper.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final AccountAdminServiceImpl service =
            new AccountAdminServiceImpl(users, events, new ApiPaths(""));

    @Test
    void adminCannotDisableTheirOwnAccount() {
        stubTarget(UserRole.ADMIN);

        assertThatThrownBy(() -> service.disable(USER_ID, 3, "reason"))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.ACCESS_DENIED));

        verify(users).selectByIdForUpdate(USER_ID);
        verifyNoMoreInteractions(users);
        verifyNoInteractions(events);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {1, 3650})
    void appliesBothAllowedDayLimitsAndAllowsPermanentDisable(Integer days) {
        var request = new DisableAccountRequest(days, "reason");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(request)).isEmpty();
        }
        stubTarget(UserRole.USER);
        when(users.disableOrExtend(USER_ID, days, "reason")).thenReturn(1);

        service.disable(USER_ID, days, "reason");

        verify(users).disableOrExtend(USER_ID, days, "reason");
        verify(events).publishEvent(new AccountSessionsInvalidated(USER_ID, null));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3651})
    void disableRequestRejectsDaysOutsideAllowedLimits(int days) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertThat(factory.getValidator().validate(new DisableAccountRequest(days, null)))
                    .singleElement().satisfies(violation ->
                            assertThat(violation.getPropertyPath().toString()).isEqualTo("days"));
        }
    }

    @Test
    void weakerSanctionDoesNotRevokeSessionsOrSendAnotherBanNotice() {
        stubTarget(UserRole.USER);
        when(users.disableOrExtend(USER_ID, 1, "reason")).thenReturn(0);

        service.disable(USER_ID, 1, "reason");

        verifyNoInteractions(events);
    }

    @Test
    void repeatedEnableNotifiesOnlyWhenTheAccountChangesState() {
        stubTarget(UserRole.USER);
        when(users.enable(USER_ID)).thenReturn(1, 0);

        service.enable(USER_ID);
        service.enable(USER_ID);

        verify(events).publishEvent(new NotificationRequested(USER_ID, NotificationType.ACCOUNT_ENABLED,
                "账号解禁", "你的账号已恢复启用。", RelatedType.USER, USER_ID));
        verifyNoMoreInteractions(events);
    }

    private void stubTarget(UserRole role) {
        var target = new User();
        target.setId(USER_ID);
        target.setRole(role);
        when(users.selectByIdForUpdate(USER_ID)).thenReturn(target);
    }
}
