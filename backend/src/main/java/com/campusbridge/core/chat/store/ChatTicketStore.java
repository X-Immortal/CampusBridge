package com.campusbridge.core.chat.store;

public interface ChatTicketStore {
    record Identity(long userId, String sid) {
    }

    void save(String ticket, Identity identity);
    Identity consume(String ticket);
}
