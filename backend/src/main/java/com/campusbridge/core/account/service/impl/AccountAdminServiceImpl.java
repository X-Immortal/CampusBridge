package com.campusbridge.core.account.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.account.dto.view.AdminUserView;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.event.AccountSessionsInvalidated;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.service.AccountAdminService;
import com.campusbridge.core.common.ApiPaths;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.common.enums.NotificationType;
import com.campusbridge.core.common.event.NotificationRequested;
import com.campusbridge.core.common.spi.RelatedType;
import com.campusbridge.core.credit.service.CreditLedger;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountAdminServiceImpl implements AccountAdminService {
    private final UserMapper users;
    private final CreditLedger credits;
    private final ApplicationEventPublisher events;
    private final ApiPaths apiPaths;

    @Override
    @Transactional
    public PagedResult<AdminUserView> list(String keyword, Boolean enabled, Boolean verified, int page, int size) {
        users.restoreExpiredAccounts();
        String filter = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var result = users.adminList(Page.of(page, size), filter, enabled, verified);
        var profiles = credits.profiles(result.getRecords().stream().map(AdminUserView.Row::userId).toList());
        var items = result.getRecords().stream()
                .map(user -> user.toView(profiles.get(user.userId()), apiPaths)).toList();
        return new PagedResult<>(items, page, size, result.getTotal());
    }

    @Override
    @Transactional
    public void disable(long userId, Integer days, String reason) {
        User target = lockUser(userId);
        if (target.getRole() == UserRole.ADMIN) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED, "不能封禁管理员账号");
        }
        String detail = reason == null || reason.isBlank() ? null : reason.strip();
        if (users.disable(userId, days, detail) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        events.publishEvent(new AccountSessionsInvalidated(userId, null));
        String duration = days == null ? "你的账号已被永久封禁。" : "你的账号已被封禁 " + days + " 天。";
        notify(userId, NotificationType.ACCOUNT_DISABLED, "账号封禁", detail == null ? duration : duration + detail);
    }

    @Override
    @Transactional
    public void enable(long userId) {
        lockUser(userId);
        if (users.enable(userId) == 1) {
            notify(userId, NotificationType.ACCOUNT_ENABLED, "账号解禁", "你的账号已恢复启用。");
        }
    }

    @Override
    public void restoreExpiredAccounts() {
        users.restoreExpiredAccounts();
    }

    private User lockUser(long userId) {
        User user = users.selectByIdForUpdate(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private void notify(long userId, NotificationType type, String title, String content) {
        events.publishEvent(new NotificationRequested(userId, type, title, content, RelatedType.USER, userId));
    }
}
