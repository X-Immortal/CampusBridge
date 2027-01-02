package com.campusbridge.chat.service;

import com.campusbridge.chat.entity.Conversation;
import java.util.UUID;

public interface ChatAccess {
    Conversation owned(UUID id, UUID userId);

    Conversation lockOwned(UUID id, UUID userId);

    Conversation lockPair(UUID a, UUID b);

    void lockExistingPair(UUID a, UUID b);

    void requireEnabled(UUID a, UUID b);

    void checkBlocks(UUID a, UUID b);
}
