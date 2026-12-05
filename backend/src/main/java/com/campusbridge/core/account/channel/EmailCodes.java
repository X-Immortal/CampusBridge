package com.campusbridge.core.account.channel;

import com.campusbridge.core.account.session.AccountDigest;
import com.campusbridge.core.account.session.AuthRedis;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import com.campusbridge.core.common.spi.EmailSender;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class EmailCodes {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<Long> ISSUE = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[2]) == 1 then return 0 end
            if tonumber(redis.call('GET', KEYS[3]) or 0) >= tonumber(ARGV[2]) or
               tonumber(redis.call('GET', KEYS[4]) or 0) >= tonumber(ARGV[3]) then return 0 end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', 600)
            redis.call('SET', KEYS[2], '1', 'EX', 60)
            for i = 3,4 do
              if redis.call('INCR', KEYS[i]) == 1 then redis.call('EXPIRE', KEYS[i], 172800) end
            end
            return 1
            """, Long.class);
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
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
        String digest = mac(purpose, actor, email, code);
        String daily = "cb:mail:" + LocalDate.now(ZoneId.of("Asia/Shanghai")) + ":";
        Long result = AuthRedis.execute(() -> redis.execute(ISSUE,
                List.of(keyName, keyName + ":cooldown", daily + address,
                daily + "ip:" + AccountDigest.sha256(ip)), digest,
                String.valueOf(mailboxLimit), String.valueOf(ipLimit)));
        if (!Long.valueOf(1).equals(result)) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_RATE_LIMITED);
        }
        try {
            sender.send(email, "CampusBridge 邮箱验证码", "验证码 " + code + "，有效期十分钟。");
        } catch (RuntimeException ex) {
            AuthRedis.execute(() -> redis.execute(CONSUME, List.of(keyName), digest));
            throw new BusinessException(ErrorCode.EMAIL_SEND_FAILED);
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
