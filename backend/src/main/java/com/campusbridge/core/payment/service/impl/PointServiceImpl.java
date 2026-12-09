package com.campusbridge.core.payment.service.impl;

import com.campusbridge.core.payment.enums.PointBizType;
import com.campusbridge.core.payment.service.PointService;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.payment.dto.view.PointAccountView;
import com.campusbridge.core.payment.dto.view.PointTransactionView;
import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.payment.channel.PointChannel;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction;
import com.campusbridge.core.payment.mapper.PointAccountMapper;
import com.campusbridge.core.payment.mapper.PointCheckInMapper;
import com.campusbridge.core.payment.mapper.PointTransactionMapper;
import java.time.LocalDate;
import java.time.ZoneId;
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
        return PointAccountView.from(updated, true);
    }

    @Override
    public PointAccountView account(long userId) {
        PointAccountView account = accounts.view(userId, LocalDate.now(BEIJING));
        if (account == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "积分账户不存在");
        }
        return account;
    }

    @Override
    public PagedResult<PointTransactionView> transactions(long userId, Long before, int page, int size) {
        var rows = transactions.transactions(new Page<>(page, size), userId, before);
        return new PagedResult<>(rows.getRecords().stream().map(PointTransactionView::from).toList(),
                page, size, rows.getTotal());
    }
}
