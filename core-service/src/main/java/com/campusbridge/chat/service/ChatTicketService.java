package com.campusbridge.chat.service;

import com.campusbridge.chat.store.ChatTicketStore.Identity;
import java.util.UUID;

public interface ChatTicketService {
    String issue(UUID userId, String sid);

    Identity consume(String ticket);
}
