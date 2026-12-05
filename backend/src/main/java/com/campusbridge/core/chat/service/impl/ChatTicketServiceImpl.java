package com.campusbridge.core.chat.service.impl;

import com.campusbridge.core.account.service.AuthService;
import com.campusbridge.core.chat.service.ChatTicketService;
import com.campusbridge.core.chat.store.ChatTicketStore;
import com.campusbridge.core.chat.store.ChatTicketStore.Identity;
import java.security.SecureRandom;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatTicketServiceImpl implements ChatTicketService {
    private final SecureRandom random = new SecureRandom();
    private final ChatTicketStore store;
    private final AuthService auth;

    @Override
    public String issue(long userId, String sid) {
        auth.requireActiveSession(sid, userId);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        store.save(ticket, new Identity(userId, sid));
        return ticket;
    }

    @Override
    public Identity consume(String ticket) {
        return ticket == null || !ticket.matches("[A-Za-z0-9_-]{43}") ? null : store.consume(ticket);
    }
}
