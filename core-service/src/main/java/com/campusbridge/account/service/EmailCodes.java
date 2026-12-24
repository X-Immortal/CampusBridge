package com.campusbridge.account.service;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.entity.User;

public interface EmailCodes {
    void issue(CodePurpose purpose, long actor, String email, String ip);
    void verify(CodePurpose purpose, long actor, String email, String code);
    String exchangeRegistrationCode(String email, String code);
    boolean consumeRegistrationToken(String email, String token);
    String exchangeResetCode(User user, String email, String code);
    boolean consumeResetToken(User user, String token);
}
