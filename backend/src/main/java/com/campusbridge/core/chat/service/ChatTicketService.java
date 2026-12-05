package com.campusbridge.core.chat.service;

import com.campusbridge.core.chat.store.ChatTicketStore.Identity;

public interface ChatTicketService {
    String issue(long userId, String sid);

    Identity consume(String ticket);
}
