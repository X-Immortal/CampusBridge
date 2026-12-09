package com.campusbridge.common.store;

import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import io.lettuce.core.RedisCommandTimeoutException;
import java.util.function.Supplier;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;

public final class RedisCommand {
    private RedisCommand() {
    }

    public static <T> T execute(Supplier<T> command) {
        try {
            return command.get();
        } catch (RedisConnectionFailureException | QueryTimeoutException | RedisCommandTimeoutException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE, ex);
        }
    }
}
