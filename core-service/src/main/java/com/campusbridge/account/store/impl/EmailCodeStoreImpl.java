package com.campusbridge.account.store.impl;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.account.store.EmailCodeStore;
import com.campusbridge.common.store.RedisCommand;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class EmailCodeStoreImpl implements EmailCodeStore {
    private static final RedisScript<Long> ISSUE = RedisScript.of(
            new ClassPathResource("redis/email-code-reserve.lua"), Long.class);
    private static final RedisScript<Long> RELEASE = RedisScript.of(
            new ClassPathResource("redis/email-code-release.lua"), Long.class);
    private static final RedisScript<Long> CONSUME = RedisScript.of(
            new ClassPathResource("redis/email-code-consume.lua"), Long.class);

    private final StringRedisTemplate redis;

    @Override
    public long reserve(Reservation reservation, int mailboxLimit, int ipLimit) {
        return RedisCommand.execute(() -> redis.execute(ISSUE, keys(reservation), reservation.value(),
                reservation.id(), String.valueOf(mailboxLimit), String.valueOf(ipLimit)));
    }

    @Override
    public void release(Reservation reservation) {
        RedisCommand.execute(() -> redis.execute(RELEASE, keys(reservation), reservation.value(), reservation.id()));
    }

    @Override
    public boolean consume(CodePurpose purpose, String email, String digest) {
        return consumeDigest(codeKey(purpose, AccountDigest.sha256(email)), digest);
    }

    @Override
    public boolean exchangeRegistrationCode(String email, String codeDigest, String tokenDigest, Duration lifetime) {
        return exchange(CodePurpose.REGISTER, email, registrationKey(email), codeDigest, tokenDigest, lifetime);
    }

    @Override
    public boolean consumeRegistrationToken(String email, String digest) {
        return consumeDigest(registrationKey(email), digest);
    }

    private static String registrationKey(String email) {
        return "cb:registration:" + AccountDigest.sha256(email);
    }

    @Override
    public boolean exchangeResetCode(String email, UUID userId, String codeDigest,
                                     String tokenDigest, Duration lifetime) {
        return exchange(CodePurpose.RESET_PASSWORD, email, resetKey(userId), codeDigest, tokenDigest, lifetime);
    }

    @Override
    public boolean consumeResetToken(UUID userId, String digest) {
        return consumeDigest(resetKey(userId), digest);
    }

    private static String resetKey(UUID userId) {
        return "cb:password-reset:" + userId;
    }

    private boolean exchange(CodePurpose purpose, String email, String tokenKey, String codeDigest,
                             String tokenDigest, Duration lifetime) {
        String code = codeKey(purpose, AccountDigest.sha256(email));
        Long used = RedisCommand.execute(() -> redis.execute(CONSUME, List.of(code, tokenKey),
                codeDigest, tokenDigest, Long.toString(lifetime.toSeconds())));
        return Long.valueOf(1).equals(used);
    }

    private boolean consumeDigest(String key, String digest) {
        Long used = RedisCommand.execute(() -> redis.execute(CONSUME, List.of(key), digest));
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
