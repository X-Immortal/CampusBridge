package com.campusbridge.core.chat.store.impl;

import com.campusbridge.core.chat.store.ChatTicketStore;
import com.campusbridge.core.common.RedisCommand;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChatTicketStoreImpl implements ChatTicketStore {
    private static final Duration LIFETIME = Duration.ofSeconds(30);
    private static final String PREFIX = "campusbridge:chat:ticket:";
    private final StringRedisTemplate redis;

    @Override
    public void save(String ticket, Identity identity) {
        RedisCommand.execute(() -> {
            redis.opsForValue().set(PREFIX + ticket, identity.userId() + ":" + identity.sid(), LIFETIME);
            return null;
        });
    }

    @Override
    public Identity consume(String ticket) {
        String payload = RedisCommand.execute(() -> redis.opsForValue().getAndDelete(PREFIX + ticket));
        if (payload == null) {
            return null;
        }
        int split = payload.indexOf(':');
        return new Identity(Long.parseLong(payload.substring(0, split)), payload.substring(split + 1));
    }
}
