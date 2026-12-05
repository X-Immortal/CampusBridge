package com.campusbridge.core.account.service;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.dto.view.LoginView;
import com.campusbridge.core.account.session.RefreshSessions.Credential;

public interface AuthService {
    record Session(LoginView view, Credential credential) {
    }

    void sendCode(CodePurpose purpose, long actorId, String email, String ip);
    long register(RegisterRequest request);
    Session login(String email, String password, String ip);
    Session refresh(String rawCookie);
    void logout(String rawCookie);
    void changePassword(long userId, String currentSid, String oldPassword, String newPassword);
    void resetPassword(String email, String code, String newPassword);
    void changeEmail(long userId, String email, String code);
}
