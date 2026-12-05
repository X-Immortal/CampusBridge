package com.campusbridge.core.account.service;

import com.campusbridge.core.account.channel.CodePurpose;

public interface EmailCodes {
    void issue(CodePurpose purpose, long actor, String email, String ip);
    void verify(CodePurpose purpose, long actor, String email, String code);
}
