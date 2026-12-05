package com.campusbridge.core.account.store;

public interface LoginAttemptStore {
    long consumeSourceAttempt(String ip);
    long accountCooldown(String accountKey);
    long recordFailure(String accountKey);
    void clearFailures(String accountKey);
}
