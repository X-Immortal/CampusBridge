package com.campusbridge.account.service;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.ConfirmRegistrationRequest;
import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.dto.view.LoginView;
import com.campusbridge.account.service.RefreshSessions.Credential;
import java.time.Instant;
import java.util.UUID;

public interface AuthService {
    record Session(LoginView view, Credential credential) {
    }

    void sendCode(CodePurpose purpose, UUID actorId, String email, String ip);
    String verifyRegistrationCode(String email, String code);
    UUID confirmRegistration(ConfirmRegistrationRequest request);
    UUID register(RegisterRequest request);
    default Session login(String email, String password) {
        return login(email, password, null);
    }

    Session login(String email, String password, String previousCookie);
    Session refresh(String rawCookie);
    void logout(String rawCookie);
    Instant requireActiveSession(String sid, UUID userId);
    void changePassword(UUID userId, String currentSid, String oldPassword, String newPassword);
    String verifyResetCode(String email, String code);
    void confirmPasswordReset(String email, String resetToken, String newPassword);
    void resetPassword(String email, String code, String newPassword);
    void changeEmail(UUID userId, String email, String code);
}
