package com.campusbridge.payment.dto.view;

import com.campusbridge.payment.entity.PointAccount;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PointAccountView(
        UUID userId,
        int balance,
        int frozenBalance,
        boolean checkedInToday,
        @Schema(description = "最近 7 天内已签到的日期，倒序") List<LocalDate> recentCheckInDates) {
    public static PointAccountView from(PointAccount account, boolean checkedInToday,
                                        List<LocalDate> recentCheckInDates) {
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(),
                checkedInToday, recentCheckInDates);
    }
}
