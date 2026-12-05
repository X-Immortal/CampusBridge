package com.campusbridge.core.account;

import com.campusbridge.core.account.channel.CodePurpose;
import com.campusbridge.core.account.channel.EmailCodes;
import com.campusbridge.core.account.session.LoginThrottle;
import com.campusbridge.core.account.session.RefreshSessions;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.event.SessionRevoked;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "CAMPUSBRIDGE_TEST_REDIS_PORT", matches = "[0-9]+")
class RedisAccountSecurityTest {
    private static LettuceConnectionFactory connection;
    private static StringRedisTemplate redis;

    @BeforeAll
    static void connect() {
        var config = new RedisStandaloneConfiguration("127.0.0.1",
                Integer.parseInt(System.getenv("CAMPUSBRIDGE_TEST_REDIS_PORT")));
        connection = new LettuceConnectionFactory(config);
        connection.afterPropertiesSet();
        redis = new StringRedisTemplate(connection);
    }

    @AfterAll
    static void close() {
        connection.destroy();
    }

    @Test
    void racingRotationsRevokeOnlyTheReplayedDevice() throws Exception {
        List<Object> events = new CopyOnWriteArrayList<>();
        var sessions = new RefreshSessions(redis, events::add);
        long account = System.nanoTime();
        var initial = sessions.open(account);
        var other = sessions.open(account);
        var pool = Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Boolean> refresh = () -> {
                try {
                    sessions.rotate(initial.cookie());
                    return true;
                } catch (BusinessException invalid) {
                    return false;
                }
            };
            var outcomes = pool.invokeAll(List.of(refresh, refresh));
            assertThat(List.of(outcomes.get(0).get(), outcomes.get(1).get())).containsExactlyInAnyOrder(true, false);
            assertThat(events).containsExactly(new SessionRevoked(account, initial.sid()));
            assertThat(sessions.active(account, initial.sid())).isFalse();
            assertThat(sessions.active(account, other.sid())).isTrue();
            sessions.logout(other.cookie());
            assertThat(sessions.active(account, other.sid())).isFalse();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void codesArePurposeBoundSingleUseAndHaveCooldown() {
        AtomicReference<String> delivered = new AtomicReference<>();
        var codes = new EmailCodes(redis, (address, subject, text) -> delivered.set(text.substring(4, 10)),
                "a private test secret", 10, 100);
        String email = UUID.randomUUID() + "@example.test";
        codes.issue(CodePurpose.REGISTER, 0, email, "127.0.0.1");
        assertThatThrownBy(() -> codes.issue(CodePurpose.REGISTER, 0, email, "127.0.0.1"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> codes.verify(CodePurpose.RESET_PASSWORD, 0, email, delivered.get()))
                .isInstanceOf(BusinessException.class);
        codes.verify(CodePurpose.REGISTER, 0, email, delivered.get());
        assertThatThrownBy(() -> codes.verify(CodePurpose.REGISTER, 0, email, delivered.get()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void fifthPasswordFailureStartsCooldown() {
        var throttle = new LoginThrottle(redis);
        String account = UUID.randomUUID().toString();
        for (int i = 0; i < 4; i++) {
            throttle.failed(account);
        }
        assertThatThrownBy(() -> throttle.failed(account)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> throttle.check("ip-" + account, account)).isInstanceOf(BusinessException.class);
    }
}
