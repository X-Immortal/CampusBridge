package com.campusbridge.core.account.channel;

import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.session.AuthRedis;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.RateLimitException;
import com.campusbridge.core.common.spi.EmailSender;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class EmailCodes {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private static final DefaultRedisScript<Long> ISSUE = new DefaultRedisScript<>("""
            if tonumber(redis.call('GET', KEYS[3]) or 0) >= tonumber(ARGV[3]) or
               tonumber(redis.call('GET', KEYS[4]) or 0) >= tonumber(ARGV[4]) then return -1 end
            local cooldown = redis.call('PTTL', KEYS[2])
            if cooldown >= 0 then return math.max(1, math.ceil(cooldown / 1000)) end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', 600)
            redis.call('SET', KEYS[2], ARGV[2], 'EX', 60)
            for i = 3,4 do
              if redis.call('INCR', KEYS[i]) == 1 then redis.call('EXPIRE', KEYS[i], 172800) end
            end
            return 0
            """, Long.class);
    private static final DefaultRedisScript<Long> RELEASE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then redis.call('DEL', KEYS[1]) end
            if redis.call('GET', KEYS[2]) == ARGV[2] then redis.call('DEL', KEYS[2]) end
            for i = 3,4 do
              if tonumber(redis.call('GET', KEYS[i]) or 0) > 0 then redis.call('DECR', KEYS[i]) end
            end
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>("""
            local code = redis.call('GET', KEYS[1])
            if not code or string.sub(code, -64) ~= ARGV[1] then return 0 end
            return redis.call('DEL', KEYS[1])
            """, Long.class);
    private final StringRedisTemplate redis;
    private final EmailSender sender;
    private final SecretKeySpec key;
    private final int mailboxLimit;
    private final int ipLimit;

    public EmailCodes(StringRedisTemplate redis, EmailSender sender, @Value("${jwt.secret}") String secret,
                      @Value("${campusbridge.mail.mailbox-daily-limit:10}") int mailboxLimit,
                      @Value("${campusbridge.mail.ip-daily-limit:100}") int ipLimit) {
        this.redis = redis;
        this.sender = sender;
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.mailboxLimit = mailboxLimit;
        this.ipLimit = ipLimit;
    }

    public void issue(CodePurpose purpose, long actor, String email, String ip) {
        String address = AccountDigest.sha256(email);
        String keyName = keyName(purpose, address);
        String code = String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
        String reservation = UUID.randomUUID().toString();
        String value = reservation + ":" + mac(purpose, actor, email, code);
        ZonedDateTime now = ZonedDateTime.now(BEIJING);
        String daily = "cb:mail:" + now.toLocalDate() + ":";
        var keys = List.of(keyName, keyName + ":cooldown", daily + address, daily + "ip:" + AccountDigest.sha256(ip));
        Long result = AuthRedis.execute(() -> redis.execute(ISSUE, keys, value, reservation,
                String.valueOf(mailboxLimit), String.valueOf(ipLimit)));
        if (result == null) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
        }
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
            AuthRedis.execute(() -> redis.execute(RELEASE, keys, value, reservation));
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED, ex);
        }
    }

    public void verify(CodePurpose purpose, long actor, String email, String code) {
        Long used = AuthRedis.execute(() -> redis.execute(CONSUME,
                List.of(keyName(purpose, AccountDigest.sha256(email))),
                mac(purpose, actor, email, code)));
        if (!Long.valueOf(1).equals(used)) {
            throw new BusinessException(ErrorCode.INVALID_EMAIL_CODE);
        }
    }

    private static String keyName(CodePurpose purpose, String address) {
        return "cb:mail:" + purpose + ":" + address;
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
