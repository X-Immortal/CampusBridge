package com.campusbridge.chat.service.impl;

import com.campusbridge.account.service.AuthService;
import com.campusbridge.chat.service.ChatTicketService;
import com.campusbridge.chat.store.ChatTicketStore;
import com.campusbridge.chat.store.ChatTicketStore.Identity;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatTicketServiceImpl implements ChatTicketService {
    private final SecureRandom random = new SecureRandom();
    private final ChatTicketStore store;
    private final AuthService auth;

    @Override
    public String issue(UUID userId, String sid) {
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
