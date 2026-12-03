package com.campusbridge.ai.tool;

import com.campusbridge.ai.config.AiProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 令牌签发与校验。
 *
 * <p>令牌形如 {@code v1.<nonce>.<expiresEpoch>.<hmac>}，签名覆盖
 * {@code sessionId|action|taskVersion|paramDigest|nonce|expires}。</p>
 *
 * <p>三个失效条件必须都成立才签发：动作是白名单里的、绑定了当前版本、绑定了参数摘要。
 * 校验时任何一项对不上就拒绝 —— 这就是「历史卡片必须失效」的实现。</p>
 */
@Component
public class TokenService {

    private static final Duration RETAIN_AFTER_EXPIRY = Duration.ofHours(1);
    private static final int DEFAULT_MAX_TRACKED = 10_000;

    private final Clock clock;
    private final byte[] secret;
    private final int ttlSeconds;
    private final int maxTracked;
    private final Map<String, ConfirmToken> issued = new ConcurrentHashMap<>();
    private final Map<String, ConfirmToken> used = new ConcurrentHashMap<>();
    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    @Autowired
    public TokenService(AiProperties properties, Clock clock) {
        this(properties, clock, DEFAULT_MAX_TRACKED);
    }

    public TokenService(AiProperties properties, Clock clock, int maxTracked) {
        this.clock = clock;
        this.ttlSeconds = properties.getToken().getTtlSeconds();
        this.maxTracked = Math.max(1, maxTracked);
        String configured = properties.getToken().getSecret();
        String material = configured == null || configured.isBlank()
                ? UUID.randomUUID().toString()
                : configured;
        this.secret = material.getBytes(StandardCharsets.UTF_8);
    }

    public synchronized ConfirmToken issue(String sessionId, String action, int taskVersion, String paramDigest) {
        purgeExpired();
        while (trackedCount() >= maxTracked) {
            evictOldest();
        }
        String nonce = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Instant expiresAt = Instant.now(clock).plusSeconds(ttlSeconds);
        String signingInput = signingInput(sessionId, action, taskVersion, paramDigest, nonce, expiresAt);
        String value = "v1." + nonce + "." + expiresAt.getEpochSecond() + "." + sign(signingInput);
        ConfirmToken token = new ConfirmToken(value, sessionId, action, taskVersion,
                paramDigest, expiresAt, nonce);
        issued.put(value, token);
        return token;
    }

    /** 严格校验：令牌必须存在、未撤销、未消费、未过期且签名有效（用于首次执行副作用动作）。 */
    public TokenCheck verify(String value) {
        if (value == null || value.isBlank()) {
            return TokenCheck.fail("缺少确认令牌");
        }
        if (revoked.containsKey(value)) {
            return TokenCheck.fail("确认卡已作废（会话已取消或已重新生成确认卡）");
        }
        if (used.containsKey(value)) {
            return TokenCheck.fail("这张确认卡已经用过了");
        }
        ConfirmToken token = issued.get(value);
        if (token == null) {
            return TokenCheck.fail("令牌不存在（可能已使用、已过期，或服务器重启过）");
        }
        if (Instant.now(clock).isAfter(token.expiresAt())) {
            return TokenCheck.fail("确认卡已过期（有效期 " + ttlSeconds + " 秒）");
        }
        if (!hasValidSignature(value, token)) {
            return TokenCheck.fail("令牌签名不对，可能被改过");
        }
        return TokenCheck.pass(token);
    }

    /**
     * 校验令牌签名与归属元数据（允许已消费令牌通过，仅用于同会话同键幂等重放识别）。
     * 已撤销、篡改或未知令牌一律拒绝。
     */
    public TokenCheck verifySignature(String value) {
        if (value == null || value.isBlank()) {
            return TokenCheck.fail("缺少确认令牌");
        }
        if (revoked.containsKey(value)) {
            return TokenCheck.fail("确认卡已作废（会话已取消或已重新生成确认卡）");
        }
        ConfirmToken token = issued.get(value);
        if (token == null) {
            token = used.get(value);
        }
        if (token == null) {
            return TokenCheck.fail("令牌不存在（可能已使用、已过期，或服务器重启过）");
        }
        if (!hasValidSignature(value, token)) {
            return TokenCheck.fail("令牌签名不对，可能被改过");
        }
        return TokenCheck.pass(token);
    }

    /** 只有真正产生业务事实之后才消费令牌；校验失败不能让令牌作废。 */
    public synchronized void consume(String value) {
        ConfirmToken removed = issued.remove(value);
        if (removed != null) {
            used.put(value, removed);
        }
    }

    /** 撤销某会话尚未消费的全部确认令牌（用于取消会话或重新签发新确认卡）。 */
    public synchronized void revokeSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Iterator<Map.Entry<String, ConfirmToken>> it = issued.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, ConfirmToken> entry = it.next();
            if (sessionId.equals(entry.getValue().sessionId())) {
                revoked.put(entry.getKey(), entry.getValue().expiresAt());
                it.remove();
            }
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public synchronized int purgeExpired() {
        Instant now = Instant.now(clock);
        Instant retainedCutoff = now.minus(RETAIN_AFTER_EXPIRY);
        int removed = 0;

        Iterator<Map.Entry<String, ConfirmToken>> issuedIt = issued.entrySet().iterator();
        while (issuedIt.hasNext()) {
            if (issuedIt.next().getValue().expiresAt().isBefore(now)) {
                issuedIt.remove();
                removed++;
            }
        }

        Iterator<Map.Entry<String, ConfirmToken>> usedIt = used.entrySet().iterator();
        while (usedIt.hasNext()) {
            if (usedIt.next().getValue().expiresAt().isBefore(retainedCutoff)) {
                usedIt.remove();
                removed++;
            }
        }

        Iterator<Map.Entry<String, Instant>> revokedIt = revoked.entrySet().iterator();
        while (revokedIt.hasNext()) {
            if (revokedIt.next().getValue().isBefore(retainedCutoff)) {
                revokedIt.remove();
                removed++;
            }
        }
        return removed;
    }

    public int issuedCount() {
        return issued.size();
    }

    public int trackedCount() {
        return issued.size() + used.size() + revoked.size();
    }

    private void evictOldest() {
        if (!revoked.isEmpty()) {
            revoked.entrySet().stream()
                    .min(Map.Entry.comparingByValue())
                    .ifPresent(entry -> revoked.remove(entry.getKey()));
            return;
        }
        if (!used.isEmpty()) {
            used.entrySet().stream()
                    .min(Comparator.comparing(entry -> entry.getValue().expiresAt()))
                    .ifPresent(entry -> used.remove(entry.getKey()));
            return;
        }
        issued.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().expiresAt()))
                .ifPresent(entry -> issued.remove(entry.getKey()));
    }

    private boolean hasValidSignature(String value, ConfirmToken token) {
        int lastDot = value.lastIndexOf('.');
        if (lastDot < 0 || lastDot + 1 >= value.length()) {
            return false;
        }
        String expected = sign(signingInput(token.sessionId(), token.action(), token.taskVersion(),
                token.paramDigest(), token.nonce(), token.expiresAt()));
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                value.substring(lastDot + 1).getBytes(StandardCharsets.UTF_8));
    }

    private String signingInput(String sessionId, String action, int taskVersion,
            String paramDigest, String nonce, Instant expiresAt) {
        return sessionId + "|" + action + "|" + taskVersion + "|" + paramDigest + "|" + nonce
                + "|" + expiresAt.getEpochSecond();
    }

    private String sign(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("无法签发令牌", e);
        }
    }
}
