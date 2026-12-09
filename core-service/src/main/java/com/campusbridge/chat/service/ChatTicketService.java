package com.campusbridge.chat.service;

import com.campusbridge.chat.store.ChatTicketStore.Identity;

public interface ChatTicketService {
    String issue(long userId, String sid);

    Identity consume(String ticket);
}
