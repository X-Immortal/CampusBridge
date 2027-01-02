package com.campusbridge.chat.store;

import java.util.UUID;

public interface ChatTicketStore {
    record Identity(UUID userId, String sid) {
    }

    void save(String ticket, Identity identity);
    Identity consume(String ticket);
}
