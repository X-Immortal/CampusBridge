package com.campusbridge.account.service;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.entity.User;

public interface EmailCodes {
    void issue(CodePurpose purpose, long actor, String email, String ip);
    void verify(CodePurpose purpose, long actor, String email, String code);
    String issueRegistrationToken(String email);
    boolean consumeRegistrationToken(String email, String token);
    String issueResetToken(User user);
    boolean consumeResetToken(User user, String token);
}
