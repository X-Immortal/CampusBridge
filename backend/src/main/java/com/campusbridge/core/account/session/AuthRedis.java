package com.campusbridge.core.account.session;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import java.util.function.Supplier;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;

public final class AuthRedis {
    private AuthRedis() {
    }

    public static <T> T execute(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (RedisConnectionFailureException | QueryTimeoutException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE, ex);
        }
    }
}
