package com.campusbridge.account.store;

import com.campusbridge.account.channel.CodePurpose;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;

public interface EmailCodeStore {
    record Reservation(CodePurpose purpose, String email, String ip, LocalDate date, String value, String id) {
    }

    long reserve(Reservation reservation, int mailboxLimit, int ipLimit);
    void release(Reservation reservation);
    boolean consume(CodePurpose purpose, String email, String digest);
    boolean exchangeRegistrationCode(String email, String codeDigest, String tokenDigest, Duration lifetime);
    boolean consumeRegistrationToken(String email, String digest);
    boolean exchangeResetCode(String email, UUID userId, String codeDigest,
                              String tokenDigest, Duration lifetime);
    boolean consumeResetToken(UUID userId, String digest);
}
