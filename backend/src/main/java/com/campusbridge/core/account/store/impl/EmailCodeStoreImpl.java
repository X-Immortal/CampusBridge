package com.campusbridge.core.account.store.impl;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.store.EmailCodeStore;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.store.AuthRedis;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class EmailCodeStoreImpl implements EmailCodeStore {
    private static final DefaultRedisScript<Long> ISSUE = AuthRedis.script("email-code-reserve", Long.class);
    private static final DefaultRedisScript<Long> RELEASE = AuthRedis.script("email-code-release", Long.class);
    private static final DefaultRedisScript<Long> CONSUME = AuthRedis.script("email-code-consume", Long.class);

    private final StringRedisTemplate redis;

    @Override
    public long reserve(Reservation reservation, int mailboxLimit, int ipLimit) {
        Long result = AuthRedis.execute(() -> redis.execute(ISSUE, keys(reservation), reservation.value(),
                reservation.id(), String.valueOf(mailboxLimit), String.valueOf(ipLimit)));
        if (result == null) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
        return result;
    }

    @Override
    public void release(Reservation reservation) {
        AuthRedis.execute(() -> redis.execute(RELEASE, keys(reservation), reservation.value(), reservation.id()));
    }

    @Override
    public boolean consume(CodePurpose purpose, String email, String digest) {
        Long used = AuthRedis.execute(() -> redis.execute(CONSUME,
                List.of(codeKey(purpose, AccountDigest.sha256(email))), digest));
        return Long.valueOf(1).equals(used);
    }

    private static List<String> keys(Reservation reservation) {
        String address = AccountDigest.sha256(reservation.email());
        String code = codeKey(reservation.purpose(), address);
        String daily = "cb:mail:" + reservation.date() + ":";
        String source = daily + "ip:" + AccountDigest.sha256(reservation.ip());
        return List.of(code, code + ":cooldown", daily + address, source);
    }

    private static String codeKey(CodePurpose purpose, String address) {
        return "cb:mail:" + purpose + ":" + address;
    }
}
