package com.campusbridge.core.chat.ws;

import com.campusbridge.core.account.session.SessionAccess;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatTickets {
    static final Duration LIFETIME = Duration.ofSeconds(30);
    private static final String PREFIX = "campusbridge:chat:ticket:";
    private final SecureRandom random = new SecureRandom();
    private final StringRedisTemplate redis;
    private final SessionAccess sessions;

    public record Identity(long userId, String sid) {
    }

    public String issue(long userId, String sid) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(PREFIX + ticket, userId + ":" + sid, LIFETIME);
        return ticket;
    }

    Identity consume(String ticket) {
        if (ticket == null || !ticket.matches("[A-Za-z0-9_-]{43}")) {
            return null;
        }
        String payload = redis.opsForValue().getAndDelete(PREFIX + ticket);
        if (payload == null) {
            return null;
        }
        int split = payload.indexOf(':');
        long userId = Long.parseLong(payload.substring(0, split));
        String sid = payload.substring(split + 1);
        return sessions.active(userId, sid) ? new Identity(userId, sid) : null;
    }
}
