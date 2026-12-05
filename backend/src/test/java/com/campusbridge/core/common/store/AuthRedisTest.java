package com.campusbridge.core.common.store;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthRedisTest {
    @Test
    void mapsConnectionPoolAndQueryFailuresToServiceUnavailable() {
        for (var cause : List.of(new RedisConnectionFailureException("connection refused"),
                new QueryTimeoutException("command timed out"),
                new DataAccessResourceFailureException("pool exhausted"))) {
            assertThatThrownBy(() -> AuthRedis.execute(() -> {
                throw cause;
            })).isInstanceOfSatisfying(BusinessException.class, error -> {
                assertThat(error.getErrorCode()).isEqualTo(ErrorCode.AUTH_SERVICE_UNAVAILABLE);
                assertThat(error.getErrorCode().getHttpStatus().value()).isEqualTo(503);
                assertThat(error.getCause()).isSameAs(cause);
            });
        }
    }
}
