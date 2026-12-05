package com.campusbridge.core.credit.service;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.credit.dto.view.CreditProfile;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.credit.mapper.CreditLedgerMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
@RequiredArgsConstructor
public class CreditLedger {
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private static final List<CreditEvent> COMPLETION = List.of(
            CreditEvent.FULFILLMENT_COMPLETED_PROVIDER, CreditEvent.FULFILLMENT_COMPLETED_REQUESTER);
    private static final List<CreditEvent> POSITIVE = List.of(
            CreditEvent.REVIEW_POSITIVE_5, CreditEvent.REVIEW_POSITIVE_4);
    private final CreditLedgerMapper mapper;

    @EventListener
    public void registered(AccountRegistered event) {
        requireWrite(mapper.open(event.userId()));
    }

    @EventListener
    public void verified(FirstVerificationApproved event) {
        apply(event.userId(), null, CreditEvent.FIRST_VERIFIED, event.verificationId());
    }

    @Transactional(readOnly = true)
    public CreditProfile profile(long userId) {
        CreditProfile result = mapper.profile(userId);
        if (result == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND, "信用档案不存在");
        }
        return result;
    }

    public void complete(long requesterId, long providerId, long fulfillmentId, boolean rewardRequester) {
        Scores scores = lockPair(requesterId, providerId);
        LocalDateTime now = LocalDateTime.now(BEIJING);
        if (alreadyCredited(requesterId, providerId, COMPLETION, now)) {
            return;
        }
        append(providerId, requesterId, CreditEvent.FULFILLMENT_COMPLETED_PROVIDER,
                scores.second(), fulfillmentId, now);
        if (rewardRequester) {
            append(requesterId, providerId, CreditEvent.FULFILLMENT_COMPLETED_REQUESTER,
                    scores.first(), fulfillmentId, now);
        }
    }

    public int apply(long userId, Long counterpartyId, CreditEvent event, long sourceId) {
        if (COMPLETION.contains(event)) {
            throw new IllegalArgumentException("履约完成应由双方统一记账");
        }
        int current = counterpartyId == null ? lock(userId) : lockPair(userId, counterpartyId).first();
        LocalDateTime now = LocalDateTime.now(BEIJING);
        if (event == CreditEvent.FIRST_VERIFIED && mapper.firstVerified(userId) != null) {
            return 0;
        }
        if (POSITIVE.contains(event)) {
            if (counterpartyId == null) {
                throw new IllegalArgumentException("好评记账需要评价者编号");
            }
            if (alreadyCredited(userId, counterpartyId, POSITIVE, now)) {
                return 0;
            }
        }
        return append(userId, counterpartyId, event, current, sourceId, now);
    }

    private boolean alreadyCredited(long left, long right, List<CreditEvent> events, LocalDateTime now) {
        LocalDateTime start = now.toLocalDate().atStartOfDay();
        return mapper.dailyRecord(left, right, events, start, start.plusDays(1)) != null;
    }

    private Scores lockPair(long first, long second) {
        if (first == second) {
            throw new IllegalArgumentException("信用交易双方不能为同一账号");
        }
        int lower = lock(Math.min(first, second));
        int higher = lock(Math.max(first, second));
        return first < second ? new Scores(lower, higher) : new Scores(higher, lower);
    }

    private int lock(long userId) {
        Integer score = mapper.lock(userId);
        if (score == null) {
            throw new BusinessException(ErrorCode.USER_001_NOT_FOUND, "信用档案不存在");
        }
        return score;
    }

    private int append(long userId, Long counterpartyId, CreditEvent event, int current,
                        long sourceId, LocalDateTime now) {
        int score = Math.max(0, Math.min(100, current + event.getDelta()));
        if (score != current) {
            requireWrite(mapper.update(userId, score, CreditLevel.of(score)));
        }
        requireWrite(mapper.append(userId, counterpartyId, event, score - current, score, sourceId, now));
        return score - current;
    }

    private void requireWrite(int count) {
        if (count != 1) {
            throw new BusinessException(ErrorCode.COMMON_999_INTERNAL_ERROR, "信用记账失败");
        }
    }

    private record Scores(int first, int second) {
    }
}
