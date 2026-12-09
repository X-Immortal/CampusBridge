package com.campusbridge.core.credit.service.impl;

import com.campusbridge.core.credit.service.CreditLedger;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.event.AccountRegistered;
import com.campusbridge.core.common.event.FirstVerificationApproved;
import com.campusbridge.core.credit.dto.view.CreditProfile;
import com.campusbridge.core.credit.enums.CreditEvent;
import com.campusbridge.core.credit.enums.CreditLevel;
import com.campusbridge.core.credit.entity.CreditRecord;
import com.campusbridge.core.credit.entity.UserCredit;
import com.campusbridge.core.credit.mapper.CreditLedgerMapper;
import com.campusbridge.core.credit.mapper.UserCreditMapper;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
@RequiredArgsConstructor
public class CreditLedgerImpl implements CreditLedger {
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private static final List<CreditEvent> COMPLETION = Arrays.stream(CreditEvent.values())
            .filter(CreditEvent::isCompletion).toList();
    private static final List<CreditEvent> POSITIVE = Arrays.stream(CreditEvent.values())
            .filter(CreditEvent::isPositiveReview).toList();
    private final CreditLedgerMapper records;
    private final UserCreditMapper credits;

    @EventListener
    @Override
    public void registered(AccountRegistered event) {
        var profile = new UserCredit();
        profile.setUserId(event.userId());
        profile.setScore(70);
        profile.setLevel(CreditLevel.of(70));
        requireWrite(credits.insert(profile));
    }

    @EventListener
    @Override
    public void verified(FirstVerificationApproved event) {
        apply(event.userId(), null, CreditEvent.FIRST_VERIFIED, event.verificationId());
    }

    @Transactional(readOnly = true)
    @Override
    public CreditProfile profile(long userId) {
        UserCredit result = credits.findByUser(userId);
        if (result == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "信用档案不存在");
        }
        return new CreditProfile(result.getScore(), result.getLevel());
    }

    @Transactional(readOnly = true)
    @Override
    public Map<Long, CreditProfile> profiles(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return credits.findByUsers(userIds).stream().collect(Collectors.toMap(UserCredit::getUserId,
                row -> new CreditProfile(row.getScore(), row.getLevel())));
    }

    @Override
    public void complete(long requesterId, long providerId, long fulfillmentId, boolean rewardRequester) {
        Scores scores = lockPair(requesterId, providerId);
        LocalDateTime now = LocalDateTime.now(BEIJING);
        LocalDateTime day = now.toLocalDate().atStartOfDay();
        if (records.dailyCompletion(requesterId, providerId, COMPLETION, day, day.plusDays(1)) != null) {
            return;
        }
        append(providerId, requesterId, CreditEvent.FULFILLMENT_COMPLETED_PROVIDER,
                scores.second(), fulfillmentId, now);
        if (rewardRequester) {
            append(requesterId, providerId, CreditEvent.FULFILLMENT_COMPLETED_REQUESTER,
                    scores.first(), fulfillmentId, now);
        }
    }

    @Override
    public int apply(long userId, Long counterpartyId, CreditEvent event, long sourceId) {
        if (event.isCompletion()) {
            throw new IllegalArgumentException("履约完成应由双方统一记账");
        }
        int current = counterpartyId == null ? lock(userId) : lockPair(userId, counterpartyId).first();
        LocalDateTime now = LocalDateTime.now(BEIJING);
        if (event == CreditEvent.FIRST_VERIFIED && records.firstVerified(userId) != null) {
            return 0;
        }
        if (event.isPositiveReview()) {
            if (counterpartyId == null) {
                throw new IllegalArgumentException("好评记账需要评价者编号");
            }
            LocalDateTime day = now.toLocalDate().atStartOfDay();
            if (records.dailyRecord(userId, counterpartyId, POSITIVE, day, day.plusDays(1)) != null) {
                return 0;
            }
        }
        return append(userId, counterpartyId, event, current, sourceId, now);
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
        Integer score = credits.lock(userId);
        if (score == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND, "信用档案不存在");
        }
        return score;
    }

    private int append(long userId, Long counterpartyId, CreditEvent event, int current,
                        long sourceId, LocalDateTime now) {
        int score = Math.max(0, Math.min(100, current + event.getDelta()));
        if (score != current) {
            requireWrite(credits.updateScore(userId, score, CreditLevel.of(score)));
        }
        var record = new CreditRecord();
        record.setUserId(userId);
        record.setCounterpartyId(counterpartyId);
        record.setEventType(event);
        record.setChangeValue(score - current);
        record.setScoreAfter(score);
        record.setReason(event.getReason());
        record.setSourceType(event.getSource());
        record.setSourceId(sourceId);
        record.setCreatedAt(now);
        requireWrite(records.insert(record));
        return score - current;
    }

    private void requireWrite(int count) {
        if (count != 1) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "信用记账失败");
        }
    }

    private record Scores(int first, int second) {
    }
}
