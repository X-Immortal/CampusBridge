package com.campusbridge.payment.dto.view;

import com.campusbridge.payment.entity.PointAccount;

public record PointAccountView(long userId, int balance, int frozenBalance, boolean checkedInToday) {
    public static PointAccountView from(PointAccount account, boolean checkedInToday) {
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(), checkedInToday);
    }
}
