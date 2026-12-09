package com.campusbridge.core.payment.dto.view;

import com.campusbridge.core.payment.entity.PointAccount;

public record PointAccountView(long userId, int balance, int frozenBalance, boolean checkedInToday) {
    public static PointAccountView from(PointAccount account, boolean checkedInToday) {
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(), checkedInToday);
    }
}
