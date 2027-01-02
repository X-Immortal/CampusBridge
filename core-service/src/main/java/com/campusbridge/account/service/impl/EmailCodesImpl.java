package com.campusbridge.account.service.impl;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.entity.User;
import com.campusbridge.account.service.EmailCodes;
import com.campusbridge.account.session.AccountDigest;
import com.campusbridge.account.store.EmailCodeStore.Reservation;
import com.campusbridge.account.store.EmailCodeStore;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.RateLimitException;
import com.campusbridge.common.spi.EmailSender;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class EmailCodesImpl implements EmailCodes {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(5);
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private final EmailCodeStore store;
    private final EmailSender sender;
    private final SecretKeySpec key;
    private final int mailboxLimit;
    private final int ipLimit;

    public EmailCodesImpl(EmailCodeStore store, EmailSender sender, @Value("${jwt.secret}") String secret,
                          @Value("${campusbridge.mail.mailbox-daily-limit:10}") int mailboxLimit,
                          @Value("${campusbridge.mail.ip-daily-limit:100}") int ipLimit) {
        this.store = store;
        this.sender = sender;
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.mailboxLimit = mailboxLimit;
        this.ipLimit = ipLimit;
    }

    @Override
    public void issue(CodePurpose purpose, UUID actor, String email, String ip) {
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String reservation = UUID.randomUUID().toString();
        String value = reservation + ":" + mac(purpose, actor, email, code);
        ZonedDateTime now = ZonedDateTime.now(BEIJING);
        var pending = new Reservation(purpose, email, ip, now.toLocalDate(), value, reservation);
        long result = store.reserve(pending, mailboxLimit, ipLimit);
        if (result == -1) {
            var nextDay = now.toLocalDate().plusDays(1).atStartOfDay(BEIJING);
            long seconds = Duration.between(now, nextDay).plusMillis(999).toSeconds();
            throw new RateLimitException(ErrorCode.EMAIL_CODE_DAILY_LIMIT_REACHED, Math.max(1, seconds));
        }
        if (result > 0) {
            throw new RateLimitException(ErrorCode.EMAIL_CODE_RATE_LIMITED, result);
        }
        try {
            sender.send(email, "CampusBridge 邮箱验证码", "验证码 " + code + "，有效期十分钟。");
        } catch (RuntimeException ex) {
            store.release(pending);
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED, ex);
        }
    }

    @Override
    public void verify(CodePurpose purpose, UUID actor, String email, String code) {
        if (!store.consume(purpose, email, mac(purpose, actor, email, code))) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    public String exchangeRegistrationCode(String email, String code) {
        String token = newToken();
        String digest = mac(CodePurpose.REGISTER, null, email, code);
        if (!store.exchangeRegistrationCode(email, digest, AccountDigest.sha256(token), TOKEN_LIFETIME)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
        return token;
    }

    @Override
    public boolean consumeRegistrationToken(String email, String token) {
        return store.consumeRegistrationToken(email, AccountDigest.sha256(token));
    }

    @Override
    public String exchangeResetCode(User user, String email, String code) {
        String token = newToken();
        String digest = mac(CodePurpose.RESET_PASSWORD, null, email, code);
        if (!store.exchangeResetCode(email, user.getId(), digest, resetDigest(user, token), TOKEN_LIFETIME)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
        return token;
    }

    @Override
    public boolean consumeResetToken(User user, String token) {
        return store.consumeResetToken(user.getId(), resetDigest(user, token));
    }

    private static String resetDigest(User user, String token) {
        return AccountDigest.sha256(user.getId() + ":" + user.getEmail() + ":" + user.getPasswordHash() + ":" + token);
    }

    private String mac(CodePurpose purpose, UUID actor, String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(
                    (purpose + ":" + actor + ":" + email + ":" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
