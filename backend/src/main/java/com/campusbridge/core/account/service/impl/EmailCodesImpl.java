package com.campusbridge.core.account.service.impl;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.service.EmailCodes;
import com.campusbridge.core.account.store.EmailCodeStore.Reservation;
import com.campusbridge.core.account.store.EmailCodeStore;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.RateLimitException;
import com.campusbridge.core.common.spi.EmailSender;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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
    public void issue(CodePurpose purpose, long actor, String email, String ip) {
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
    public void verify(CodePurpose purpose, long actor, String email, String code) {
        if (!store.consume(purpose, email, mac(purpose, actor, email, code))) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
    }

    private String mac(CodePurpose purpose, long actor, String email, String code) {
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
