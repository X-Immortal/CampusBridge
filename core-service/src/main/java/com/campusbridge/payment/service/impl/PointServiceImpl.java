package com.campusbridge.payment.service.impl;

import com.campusbridge.payment.enums.PointBizType;
import com.campusbridge.payment.service.PointService;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.page.PagedResult;
import com.campusbridge.payment.dto.view.PointAccountView;
import com.campusbridge.payment.dto.view.PointTransactionView;
import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.FirstVerificationApproved;
import com.campusbridge.payment.channel.PointChannel;
import com.campusbridge.payment.entity.PointAccount;
import com.campusbridge.payment.entity.PointTransaction;
import com.campusbridge.payment.mapper.PointAccountMapper;
import com.campusbridge.payment.mapper.PointCheckInMapper;
import com.campusbridge.payment.mapper.PointTransactionMapper;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PointServiceImpl implements PointService {
    private static final int CHECK_IN_POINTS = 5;
    private static final int STREAK_LOOKBACK_DAYS = 365;
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private final PointAccountMapper accounts;
    private final PointCheckInMapper checkIns;
    private final PointTransactionMapper transactions;
    private final PointChannel points;

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void open(AccountRegistered event) {
        if (accounts.open(event.userId()) != 1) {
            throw new IllegalStateException("积分开户失败");
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void awardVerification(FirstVerificationApproved event) {
        PointAccount account = points.lock(event.userId());
        if (!transactions.hasVerificationAward(event.userId())) {
            points.change(account, 100, 0, PointTransaction.Type.INITIAL_VERIFICATION,
                    null, PointBizType.VERIFICATION, event.verificationId(), "首次实名认证奖励");
        }
    }

    @Transactional
    @Override
    public PointAccountView checkIn(long userId) {
        PointAccount account = points.lock(userId);
        LocalDate today = LocalDate.now(BEIJING);
        try {
            if (checkIns.insertCheckIn(userId, today, CHECK_IN_POINTS) != 1) {
                throw new IllegalStateException("签到记录写入失败");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.ALREADY_CHECKED_IN_TODAY);
        }
        PointAccount updated = points.change(account, CHECK_IN_POINTS, 0, PointTransaction.Type.DAILY_CHECK_IN,
                null, PointBizType.CHECK_IN, null, "每日签到 " + today);
        LocalDate first = today.minusDays(STREAK_LOOKBACK_DAYS);
        return view(updated, true, checkIns.selectDates(userId, first, today));
    }

    @Override
    public PointAccountView account(long userId) {
        var account = accounts.view(userId, LocalDate.now(BEIJING));
        if (account == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "积分账户不存在");
        }
        LocalDate today = LocalDate.now(BEIJING);
        var dates = checkIns.selectDates(userId, today.minusDays(STREAK_LOOKBACK_DAYS), today);
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(),
                account.checkedInToday(), streak(today, account.checkedInToday(), dates), recent(today, dates));
    }

    private PointAccountView view(PointAccount account, boolean checkedInToday, List<LocalDate> dates) {
        LocalDate today = LocalDate.now(BEIJING);
        return new PointAccountView(account.userId(), account.balance(), account.frozenBalance(),
                checkedInToday, streak(today, checkedInToday, dates), recent(today, dates));
    }

    private int streak(LocalDate today, boolean checkedInToday, List<LocalDate> dates) {
        LocalDate cursor = checkedInToday ? today : today.minusDays(1);
        int streak = 0;
        for (LocalDate date : dates) {
            if (!date.equals(cursor)) {
                break;
            }
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private List<LocalDate> recent(LocalDate today, List<LocalDate> dates) {
        LocalDate weekStart = today.minusDays(6);
        return dates.stream().filter(date -> !date.isBefore(weekStart)).toList();
    }

    @Override
    public PagedResult<PointTransactionView> transactions(long userId, Long before, int page, int size) {
        var rows = transactions.transactions(new Page<>(page, size), userId, before);
        return new PagedResult<>(rows.getRecords().stream().map(PointTransactionView::from).toList(),
                page, size, rows.getTotal());
    }
}
