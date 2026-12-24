package com.campusbridge.account.service.impl;

import com.campusbridge.common.enums.NotificationType;
import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.dto.request.ConfirmRegistrationRequest;
import com.campusbridge.account.dto.request.RegisterRequest;
import com.campusbridge.account.dto.view.LoginView;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.entity.UserProfile;
import com.campusbridge.account.enums.UserRole;
import com.campusbridge.account.event.AccountSessionsInvalidated;
import com.campusbridge.account.mapper.CampusVerificationMapper;
import com.campusbridge.account.mapper.UserMapper;
import com.campusbridge.account.mapper.UserProfileMapper;
import com.campusbridge.account.security.JwtTokenIssuer;
import com.campusbridge.account.service.AuthService;
import com.campusbridge.account.service.EmailCodes;
import com.campusbridge.account.service.LoginThrottle;
import com.campusbridge.account.service.RefreshSessions;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ContentBlockedException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.contentcheck.ContentChecker;
import com.campusbridge.common.event.AccountRegistered;
import com.campusbridge.common.event.NotificationRequested;
import com.campusbridge.common.spi.RelatedType;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UserMapper users;
    private final UserProfileMapper profiles;
    private final CampusVerificationMapper verifications;
    private final PasswordEncoder passwords;
    private final AuthenticationManager authentication;
    private final EmailCodes codes;
    private final LoginThrottle throttle;
    private final RefreshSessions sessions;
    private final JwtTokenIssuer tokens;
    private final ContentChecker checker;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transactions;

    @Override
    public void sendCode(CodePurpose purpose, long actorId, String email, String ip) {
        email = normalizedEmail(email);
        User existing = users.byEmail(email);
        if (purpose == CodePurpose.RESET_PASSWORD && existing == null) {
            return;
        }
        if (purpose == CodePurpose.RESET_PASSWORD) {
            requireEnabled(existing);
        } else if (existing != null) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        codes.issue(purpose, actorId, email, ip);
    }

    @Override
    public String verifyRegistrationCode(String email, String code) {
        String address = availableEmail(email);
        codes.verify(CodePurpose.REGISTER, 0, address, code);
        return codes.issueRegistrationToken(address);
    }

    @Override
    @Transactional
    public long confirmRegistration(ConfirmRegistrationRequest request) {
        String email = availableEmail(request.email());
        String nickname = registrationNickname(request.nickname());
        if (!codes.consumeRegistrationToken(email, request.registrationToken())) {
            throw new BusinessException(ErrorCode.INVALID_REGISTRATION_TOKEN);
        }
        return createAccount(email, request.password(), nickname);
    }

    @Override
    @Transactional
    public long register(RegisterRequest request) {
        String email = availableEmail(request.email());
        String nickname = registrationNickname(request.nickname());
        codes.verify(CodePurpose.REGISTER, 0, email, request.code());
        return createAccount(email, request.password(), nickname);
    }

    private String availableEmail(String email) {
        String address = normalizedEmail(email);
        if (users.byEmail(address) != null) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        return address;
    }

    private String registrationNickname(String requested) {
        String nickname = requested == null
                ? String.format(Locale.ROOT, "同学%06d", RANDOM.nextInt(1_000_000)) : requested;
        ContentBlockedException.requireAllowed(checker.check(ContentChecker.Mode.IMMEDIATE, nickname));
        return nickname;
    }

    private long createAccount(String email, String password, String nickname) {
        var user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwords.encode(password));
        user.setRole(UserRole.USER);
        user.setEnabled(1);
        if (users.insert(user) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        var profile = new UserProfile();
        profile.setUserId(user.getId());
        profile.setNickname(nickname);
        if (profiles.insert(profile) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        events.publishEvent(new AccountRegistered(user.getId()));
        events.publishEvent(new NotificationRequested(user.getId(), NotificationType.WELCOME, "欢迎加入 CampusBridge",
                "你可以发帖、评论和私信同学。完成校园实名后，就能发布任务和接单。", RelatedType.USER, user.getId()));
        return user.getId();
    }

    @Override
    public Session login(String email, String password, String previousCookie) {
        email = normalizedEmail(email);
        User user = users.byEmail(email);
        String key = user == null ? AccountDigest.sha256(email) : user.getId().toString();
        throttle.checkAccount(key);
        if (user != null && user.getDisabledUntil() != null) {
            users.restoreExpired(user.getId());
        }
        try {
            var credentials = UsernamePasswordAuthenticationToken.unauthenticated(email, password);
            var login = authentication.authenticate(credentials);
            if (user == null || !key.equals(login.getName())) {
                throw new BadCredentialsException("Account changed during login");
            }
        } catch (BadCredentialsException ex) {
            throttle.failed(key);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        } catch (DisabledException ex) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        throttle.succeeded(key);
        return transactions.execute(status -> openSession(user, previousCookie));
    }

    private Session openSession(User authenticated, String previousCookie) {
        // Recheck the account after BCrypt and serialize session creation with account updates.
        User current = users.selectByIdForUpdate(authenticated.getId());
        requireEnabled(current);
        if (!Objects.equals(authenticated.getPasswordHash(), current.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        var credential = sessions.prepare(current.getId());
        var access = accessToken(current, credential.sid());
        sessions.open(credential, previousCookie);
        return new Session(access, credential);
    }

    @Override
    public Session refresh(String rawCookie) {
        var previous = sessions.validate(rawCookie);
        User user = users.selectSessionIdentity(previous.userId());
        if (user != null && user.getDisabledUntil() != null) {
            users.restoreExpired(previous.userId());
            user = users.selectSessionIdentity(previous.userId());
        }
        if (!enabled(user)) {
            sessions.logout(rawCookie);
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
        var access = accessToken(user, previous.sid());
        return new Session(access, sessions.rotate(previous));
    }

    private LoginView accessToken(User user, String sid) {
        boolean verified = verifications.hasVerifiedSubmission(user.getId());
        return new LoginView(tokens.issueAccessToken(user.getId(), user.getRole(), verified, sid),
                JwtTokenIssuer.LIFETIME_SECONDS);
    }

    private static void requireEnabled(User user) {
        if (!enabled(user)) {
            throw new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED);
        }
    }

    private static boolean enabled(User user) {
        return user != null && Integer.valueOf(1).equals(user.getEnabled());
    }

    private static String normalizedEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请输入邮箱");
        }
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public void logout(String rawCookie) {
        sessions.logout(rawCookie);
    }

    @Override
    public Instant requireActiveSession(String sid, long userId) {
        return sessions.requireActive(userId, sid);
    }

    @Override
    @Transactional
    public void changePassword(long userId, String currentSid, String oldPassword, String newPassword) {
        User user = users.selectByIdForUpdate(userId);
        requireEnabled(user);
        if (!passwords.matches(oldPassword, user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "当前密码不正确");
        }
        updatePassword(userId, currentSid, newPassword, false);
    }

    @Override
    @Transactional
    public String verifyResetCode(String email, String code) {
        email = normalizedEmail(email);
        User user = users.byEmailLocked(email);
        if (!enabled(user)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
        codes.verify(CodePurpose.RESET_PASSWORD, 0, email, code);
        return codes.issueResetToken(user);
    }

    @Override
    @Transactional
    public void confirmPasswordReset(String email, String resetToken, String newPassword) {
        User user = users.byEmailLocked(normalizedEmail(email));
        if (!enabled(user) || !codes.consumeResetToken(user, resetToken)) {
            throw new BusinessException(ErrorCode.INVALID_PASSWORD_RESET_TOKEN);
        }
        updatePassword(user.getId(), null, newPassword, true);
    }

    @Override
    @Transactional
    public void resetPassword(String email, String code, String newPassword) {
        email = normalizedEmail(email);
        User user = users.byEmailLocked(email);
        requireEnabled(user);
        codes.verify(CodePurpose.RESET_PASSWORD, 0, email, code);
        updatePassword(user.getId(), null, newPassword, true);
    }

    private void updatePassword(long userId, String preserveSid, String newPassword, boolean resetThrottle) {
        if (users.updatePassword(userId, passwords.encode(newPassword), LocalDateTime.now()) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
        events.publishEvent(new AccountSessionsInvalidated(userId, preserveSid, resetThrottle));
    }

    @Override
    @Transactional
    public void changeEmail(long userId, String email, String code) {
        email = normalizedEmail(email);
        requireEnabled(users.selectByIdForUpdate(userId));
        if (users.byEmail(email) != null) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        codes.verify(CodePurpose.CHANGE_EMAIL, userId, email, code);
        if (users.updateEmail(userId, email, LocalDateTime.now()) != 1) {
            throw new BusinessException(ErrorCode.RESOURCE_CONFLICT);
        }
    }
}
