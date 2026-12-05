package com.campusbridge.core.payment.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.PagedResult;
import com.campusbridge.core.payment.dto.view.PointTransactionView;
import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.payment.channel.PointChannel;
import com.campusbridge.core.payment.entity.PointAccount;
import com.campusbridge.core.payment.entity.PointTransaction;
import com.campusbridge.core.payment.mapper.PaymentMapper;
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
public class PointService {
    private final PaymentMapper mapper;
    private final PointChannel points;

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void open(AccountRegistered event) {
        if (mapper.open(event.userId()) != 1) {
            throw new IllegalStateException("积分开户失败");
        }
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void awardVerification(FirstVerificationApproved event) {
        PointAccount account = points.lock(event.userId());
        if (mapper.verificationAwards(event.userId()) == 0) {
            points.change(account, 100, 0, PointTransaction.Type.INITIAL_VERIFICATION,
                    null, "VERIFICATION", event.verificationId(), "首次实名认证奖励");
        }
    }

    @Transactional
    public PointAccount checkIn(long userId) {
        PointAccount account = points.lock(userId);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        try {
            if (mapper.insertCheckIn(userId, today) != 1) {
                throw new IllegalStateException("签到记录写入失败");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.ALREADY_CHECKED_IN_TODAY);
        }
        return points.change(account, 5, 0, PointTransaction.Type.DAILY_CHECK_IN, null, "CHECK_IN",
                null, "每日签到 " + today);
    }

    public PointAccount account(long userId) {
        PointAccount account = mapper.account(userId);
        if (account == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "积分账户不存在");
        }
        return account;
    }

    public PagedResult<PointTransactionView> transactions(long userId, Long before, int page, int size) {
        var rows = mapper.transactions(new Page<>(page, size), userId, before);
        return new PagedResult<>(rows.getRecords().stream().map(PointTransactionView::from).toList(),
                page, size, rows.getTotal());
    }
}
