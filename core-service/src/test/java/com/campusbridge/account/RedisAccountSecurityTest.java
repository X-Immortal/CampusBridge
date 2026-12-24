package com.campusbridge.account;

import com.campusbridge.account.channel.CodePurpose;
import com.campusbridge.account.service.impl.EmailCodesImpl;
import com.campusbridge.account.service.impl.LoginThrottleImpl;
import com.campusbridge.account.service.impl.RefreshSessionsImpl;
import com.campusbridge.account.store.EmailCodeStore.Reservation;
import com.campusbridge.account.store.impl.EmailCodeStoreImpl;
import com.campusbridge.account.store.impl.LoginAttemptStoreImpl;
import com.campusbridge.account.store.impl.RefreshSessionStoreImpl;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.campusbridge.common.error.RateLimitException;
import com.campusbridge.common.event.SessionRevoked;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataAccessException;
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
        var sessions = new RefreshSessionsImpl(new RefreshSessionStoreImpl(redis), events::add);
        long account = System.nanoTime();
        var initial = sessions.open(account);
        var other = sessions.open(account);
        var pool = Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Boolean> refresh = () -> {
                try {
                    sessions.rotate(sessions.validate(initial.cookie()));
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
        var codes = new EmailCodesImpl(new EmailCodeStoreImpl(redis),
                (address, subject, text) -> delivered.set(text.substring(4, 10)),
                "a private test secret", 10, 100);
        String email = UUID.randomUUID() + "@example.test";
        codes.issue(CodePurpose.REGISTER, 0, email, "127.0.0.1");
        assertThatThrownBy(() -> codes.issue(CodePurpose.REGISTER, 0, email, "127.0.0.1"))
                .isInstanceOfSatisfying(RateLimitException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EMAIL_CODE_RATE_LIMITED);
                    assertThat(error.getRetryAfterSeconds()).isBetween(1L, 60L);
                });
        assertThatThrownBy(() -> codes.verify(CodePurpose.RESET_PASSWORD, 0, email, delivered.get()))
                .isInstanceOf(BusinessException.class);
        codes.verify(CodePurpose.REGISTER, 0, email, delivered.get());
        assertThatThrownBy(() -> codes.verify(CodePurpose.REGISTER, 0, email, delivered.get()))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void tokenWriteFailureLeavesCodeAvailableForExactlyOneExchange() throws Exception {
        var store = new EmailCodeStoreImpl(redis);
        String email = UUID.randomUUID() + "@example.test";
        String digest = "a".repeat(64);
        var reservation = new Reservation(CodePurpose.REGISTER, email, "127.0.0.1",
                java.time.LocalDate.now(), "id:" + digest, "id");
        assertThat(store.reserve(reservation, 10, 100)).isZero();
        String first = "b".repeat(64);
        String second = "c".repeat(64);
        assertThatThrownBy(() -> store.exchangeRegistrationCode(email, digest, first, Duration.ZERO))
                .isInstanceOf(DataAccessException.class);
        assertThat(store.consumeRegistrationToken(email, first)).isFalse();
        var pool = Executors.newFixedThreadPool(2);
        try {
            List<java.util.concurrent.Callable<Boolean>> attempts = List.of(
                    () -> store.exchangeRegistrationCode(email, digest, first, Duration.ofMinutes(5)),
                    () -> store.exchangeRegistrationCode(email, digest, second, Duration.ofMinutes(5)));
            var outcomes = pool.invokeAll(attempts);
            boolean firstWon = outcomes.get(0).get();
            assertThat(outcomes.get(1).get()).isEqualTo(!firstWon);
            assertThat(store.consumeRegistrationToken(email, firstWon ? second : first)).isFalse();
            assertThat(store.consumeRegistrationToken(email, firstWon ? first : second)).isTrue();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void failedEmailRestoresCooldownAndBothDailyQuotas() {
        var attempts = new java.util.concurrent.atomic.AtomicInteger();
        var codes = new EmailCodesImpl(new EmailCodeStoreImpl(redis), (address, subject, text) -> {
            if (attempts.incrementAndGet() == 1) {
                throw new IllegalStateException("mail unavailable");
            }
        }, "a private test secret", 1, 1);
        String email = UUID.randomUUID() + "@example.test";
        String ip = UUID.randomUUID().toString();
        assertThatThrownBy(() -> codes.issue(CodePurpose.REGISTER, 0, email, ip))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EMAIL_SEND_FAILED));
        codes.issue(CodePurpose.REGISTER, 0, email, ip);
        assertThatThrownBy(() -> codes.issue(CodePurpose.RESET_PASSWORD, 0, email, ip))
                .isInstanceOfSatisfying(RateLimitException.class, error -> {
                    assertThat(error.getErrorCode()).isEqualTo(ErrorCode.EMAIL_CODE_DAILY_LIMIT_REACHED);
                    assertThat(error.getRetryAfterSeconds()).isBetween(1L, 86400L);
                });
        assertThat(attempts.get()).isEqualTo(2);
    }

    @Test
    void fifthPasswordFailureStartsCooldown() {
        var throttle = new LoginThrottleImpl(new LoginAttemptStoreImpl(redis));
        String account = UUID.randomUUID().toString();
        for (int i = 0; i < 4; i++) {
            throttle.failed(account);
        }
        assertThatThrownBy(() -> throttle.failed(account)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> throttle.checkAccount(account)).isInstanceOf(BusinessException.class);
    }
}
