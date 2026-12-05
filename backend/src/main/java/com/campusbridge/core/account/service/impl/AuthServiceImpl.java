package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.channel.EmailCodes;
import com.campusbridge.core.account.dto.request.RegisterRequest;
import com.campusbridge.core.account.dto.view.LoginView;
import com.campusbridge.core.account.entity.User;
import com.campusbridge.core.account.entity.UserProfile;
import com.campusbridge.core.account.enums.UserRole;
import com.campusbridge.core.account.enums.VerificationStatus;
import com.campusbridge.core.account.mapper.CampusVerificationMapper;
import com.campusbridge.core.account.mapper.UserMapper;
import com.campusbridge.core.account.mapper.UserProfileMapper;
import com.campusbridge.core.account.security.JwtTokenIssuer;
import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.session.LoginThrottle;
import com.campusbridge.core.account.session.RefreshSessions;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.contentcheck.ContentChecker;
import com.campusbridge.core.common.event.AccountRegistered;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserMapper users;
    private final UserProfileMapper profiles;
    private final CampusVerificationMapper verifications;
    private final PasswordEncoder passwords;
    private final EmailCodes codes;
    private final LoginThrottle throttle;
    private final RefreshSessions sessions;
    private final JwtTokenIssuer tokens;
    private final ContentChecker checker;
    private final ApplicationEventPublisher events;

    @Override
    public void sendCode(CodePurpose purpose, long actorId, String email, String ip) {
        User existing = users.byEmail(email);
        if (purpose == CodePurpose.RESET_PASSWORD && existing == null) {
            return;
        }
        if (purpose != CodePurpose.RESET_PASSWORD && existing != null) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "邮箱已注册");
        }
        codes.issue(purpose, actorId, email, ip);
    }

    @Override
    @Transactional
    public long register(RegisterRequest request) {
        if (users.byEmail(request.email()) != null) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "邮箱已注册");
        }
        String nickname = request.nickname() == null
                ? String.format(Locale.ROOT, "同学%06d", RANDOM.nextInt(1_000_000)) : request.nickname();
        if (checker.check(ContentChecker.Mode.IMMEDIATE, nickname).verdict() == ContentChecker.Verdict.REJECT) {
            throw new BusinessException(ErrorCode.CONTENT_001_BLOCKED);
        }
        codes.verify(CodePurpose.REGISTER, 0, request.email(), request.code());
        var user = new User();
        user.setEmail(request.email());
        user.setPasswordHash(passwords.encode(request.password()));
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(user.getCreatedAt());
        if (users.insert(user) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
        var profile = new UserProfile();
        profile.setUserId(user.getId());
        profile.setNickname(nickname);
        profile.setCreatedAt(user.getCreatedAt());
        profile.setUpdatedAt(user.getCreatedAt());
        if (profiles.insert(profile) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
        events.publishEvent(new AccountRegistered(user.getId()));
        return user.getId();
    }

    @Override
    @Transactional
    public Session login(String email, String password, String ip) {
        User user = users.byEmailLocked(email);
        String key = user == null ? AccountDigest.sha256(email) : user.getId().toString();
        throttle.check(ip, key);
        if (user == null || !passwords.matches(password, user.getPasswordHash())) {
            throttle.failed(key);
            throw new BusinessException(ErrorCode.AUTH_002_INVALID_CREDENTIALS, "邮箱或密码错误");
        }
        requireEnabled(user);
        throttle.succeeded(key);
        return session(user, sessions.open(user.getId()));
    }

    @Override
    public Session refresh(String rawCookie) {
        var credential = sessions.rotate(rawCookie);
        User user = users.selectSessionIdentity(credential.userId());
        requireEnabled(user);
        return session(user, credential);
    }

    private Session session(User user, RefreshSessions.Credential credential) {
        var profile = profiles.selectByUserId(user.getId());
        var verified = verifications.selectLatestByUserId(user.getId());
        return new Session(new LoginView(user.getId(), profile.getNickname(), user.getRole(),
                verified != null && verified.getStatus() == VerificationStatus.VERIFIED,
                tokens.issueAccessToken(user.getId(), user.getRole(), credential.sid())), credential);
    }

    private static void requireEnabled(User user) {
        if (user == null || !Integer.valueOf(1).equals(user.getEnabled())) {
            throw new BusinessException(ErrorCode.AUTH_001_UNAUTHORIZED);
        }
    }

    @Override
    public void logout(String rawCookie) {
        sessions.logout(rawCookie);
    }

    @Override
    @Transactional
    public void changePassword(long userId, String currentSid, String oldPassword, String newPassword) {
        User user = users.selectByIdForUpdate(userId);
        requireEnabled(user);
        if (!passwords.matches(oldPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.AUTH_002_INVALID_CREDENTIALS, "原密码不正确");
        }
        updatePassword(userId, currentSid, newPassword);
    }

    @Override
    @Transactional
    public void resetPassword(String email, String code, String newPassword) {
        User user = users.byEmailLocked(email);
        requireEnabled(user);
        codes.verify(CodePurpose.RESET_PASSWORD, 0, email, code);
        updatePassword(user.getId(), null, newPassword);
    }

    private void updatePassword(long userId, String preserveSid, String newPassword) {
        if (users.updatePassword(userId, passwords.encode(newPassword), LocalDateTime.now()) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
        events.publishEvent(new AccountSessionsInvalidated(userId, preserveSid));
    }

    @Override
    @Transactional
    public void changeEmail(long userId, String email, String code) {
        requireEnabled(users.selectByIdForUpdate(userId));
        if (users.byEmail(email) != null) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT, "邮箱已注册");
        }
        codes.verify(CodePurpose.CHANGE_EMAIL, userId, email, code);
        if (users.updateEmail(userId, email, LocalDateTime.now()) != 1) {
            throw new BusinessException(ErrorCode.COMMON_003_CONFLICT);
        }
    }
}
