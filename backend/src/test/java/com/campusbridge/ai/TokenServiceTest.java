package com.campusbridge.ai;

import com.campusbridge.ai.config.AiProperties;
import com.campusbridge.ai.tool.ConfirmToken;
import com.campusbridge.ai.tool.TokenCheck;
import com.campusbridge.ai.tool.TokenService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

/** 确认令牌：绑定版本与参数摘要、只能用一次、过期就废。 */
class TokenServiceTest {

    private final AiProperties properties = AiFixture.properties("rule");

    @Test
    void 签发后可以校验通过() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        ConfirmToken token = service.issue("s-1", "createTask", 3, "digest-A");
        TokenCheck check = service.verify(token.value());
        assertThat(check.ok()).isTrue();
        assertThat(check.token().taskVersion()).isEqualTo(3);
        assertThat(check.token().paramDigest()).isEqualTo("digest-A");
    }

    @Test
    void 用过一次就失效() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        ConfirmToken token = service.issue("s-1", "createTask", 3, "digest-A");
        service.consume(token.value());
        assertThat(service.verify(token.value()).ok()).isFalse();
    }

    @Test
    void 改过的令牌被识破() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        ConfirmToken token = service.issue("s-1", "createTask", 3, "digest-A");
        String tampered = token.value().substring(0, token.value().length() - 2) + "zz";
        assertThat(service.verify(tampered).ok()).isFalse();
    }

    @Test
    void 过期之后失效() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-05T01:30:00Z"));
        TokenService service = new TokenService(properties, clock);
        ConfirmToken token = service.issue("s-1", "createTask", 3, "digest-A");
        clock.advanceSeconds(301);
        TokenCheck check = service.verify(token.value());
        assertThat(check.ok()).isFalse();
        assertThat(check.reason()).contains("过期");
    }

    @Test
    void 空令牌直接拒绝() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        assertThat(service.verify(null).ok()).isFalse();
        assertThat(service.verify("  ").ok()).isFalse();
    }

    @Test
    void 撤销会话令牌后该会话所有未消费令牌失效且不影响其他会话() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        ConfirmToken first = service.issue("s-1", "createTask", 2, "digest-1");
        ConfirmToken second = service.issue("s-1", "createTask", 3, "digest-2");
        ConfirmToken other = service.issue("s-2", "createTask", 1, "digest-other");

        service.revokeSession("s-1");

        assertThat(service.verify(first.value()).ok()).isFalse();
        assertThat(service.verifySignature(first.value()).ok()).isFalse();
        assertThat(service.verify(second.value()).ok()).isFalse();
        assertThat(service.verifySignature(second.value()).ok()).isFalse();
        assertThat(service.verify(other.value()).ok()).isTrue();
    }

    @Test
    void 已消费令牌严格校验拒绝但验签保留元数据供同会话幂等识别() {
        TokenService service = new TokenService(properties, AiFixture.CLOCK);
        ConfirmToken token = service.issue("s-1", "createTask", 3, "digest-A");
        service.consume(token.value());

        assertThat(service.verify(token.value()).ok()).isFalse();
        TokenCheck sigCheck = service.verifySignature(token.value());
        assertThat(sigCheck.ok()).isTrue();
        assertThat(sigCheck.token().sessionId()).isEqualTo("s-1");
        assertThat(sigCheck.token().paramDigest()).isEqualTo("digest-A");
    }

    @Test
    void purgeExpiredCleansIssuedImmediatelyAndRetainedUsedRevokedAfterGracePeriod() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-05T01:30:00Z"));
        TokenService service = new TokenService(properties, clock);
        ConfirmToken expiredIssued = service.issue("s-issued", "createTask", 1, "d-1");
        ConfirmToken usedToken = service.issue("s-used", "createTask", 1, "d-2");
        service.consume(usedToken.value());
        service.issue("s-revoked", "createTask", 1, "d-3");
        service.revokeSession("s-revoked");

        int ttl = properties.getToken().getTtlSeconds();
        clock.advanceSeconds(ttl + 10L);
        int firstPurge = service.purgeExpired();
        assertThat(firstPurge).isEqualTo(1);
        assertThat(service.verify(expiredIssued.value()).ok()).isFalse();
        assertThat(service.verifySignature(usedToken.value()).ok()).isTrue();
        assertThat(service.trackedCount()).isEqualTo(2);

        clock.advanceSeconds(3600L);
        int secondPurge = service.purgeExpired();
        assertThat(secondPurge).isEqualTo(2);
        assertThat(service.trackedCount()).isZero();
    }

    @Test
    void issueEvictsOldestTrackedTokenWhenCapacityReached() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-05T01:30:00Z"));
        TokenService service = new TokenService(properties, clock, 2);
        ConfirmToken first = service.issue("s-1", "createTask", 1, "d-1");
        clock.advanceSeconds(1);
        ConfirmToken second = service.issue("s-2", "createTask", 1, "d-2");
        clock.advanceSeconds(1);
        ConfirmToken third = service.issue("s-3", "createTask", 1, "d-3");

        assertThat(service.trackedCount()).isEqualTo(2);
        assertThat(service.verify(first.value()).ok()).isFalse();
        assertThat(service.verify(second.value()).ok()).isTrue();
        assertThat(service.verify(third.value()).ok()).isTrue();
    }

    static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advanceSeconds(long seconds) {
            instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return AiFixture.ZONE;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
