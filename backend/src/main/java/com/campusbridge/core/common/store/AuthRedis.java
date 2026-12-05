package com.campusbridge.core.common.store;

import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import java.util.function.Supplier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.script.DefaultRedisScript;

public final class AuthRedis {
    private AuthRedis() {
    }

    public static <T> DefaultRedisScript<T> script(String name, Class<T> resultType) {
        var script = new DefaultRedisScript<T>();
        script.setLocation(new ClassPathResource("redis/" + name + ".lua"));
        script.setResultType(resultType);
        return script;
    }

    public static <T> T execute(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (DataAccessException ex) {
            throw new BusinessException(ErrorCode.AUTH_SERVICE_UNAVAILABLE, ex);
        }
    }
}
