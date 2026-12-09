package com.campusbridge.core.account.task;

import com.campusbridge.core.account.service.AccountAdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AccountDisableExpiryTask {
    private final AccountAdminService accounts;

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public void restoreExpiredAccounts() {
        accounts.restoreExpiredAccounts();
    }
}
