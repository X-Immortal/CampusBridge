package com.campusbridge.account.store;

import com.campusbridge.account.channel.CodePurpose;
import java.time.LocalDate;

public interface EmailCodeStore {
    record Reservation(CodePurpose purpose, String email, String ip, LocalDate date, String value, String id) {
    }

    long reserve(Reservation reservation, int mailboxLimit, int ipLimit);
    void release(Reservation reservation);
    boolean consume(CodePurpose purpose, String email, String digest);
}
