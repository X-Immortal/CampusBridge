package com.campusbridge.payment.dto.view;

import com.campusbridge.payment.entity.PointAccount;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

public record PointAccountView(
        long userId,
        int balance,
        int frozenBalance,
        boolean checkedInToday,
        @Schema(description = "截至今日的连续签到天数") int streakDays,
        @Schema(description = "最近 7 天内已签到的日期，倒序") List<LocalDate> recentCheckInDates) {
    public PointAccountView {
        recentCheckInDates = recentCheckInDates == null ? List.of() : recentCheckInDates;
    }

    public static PointAccountView from(PointAccount account, boolean checkedInToday,
                                        int streakDays, List<LocalDate> recentCheckInDates) {
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(),
                checkedInToday, streakDays, recentCheckInDates);
    }
}
