package com.campusbridge.core.chat.service;

import com.campusbridge.core.chat.entity.Conversation;

public interface ChatAccess {
    Conversation owned(long id, long userId);

    Conversation lockOwned(long id, long userId);

    Conversation lockPair(long a, long b);

    void lockExistingPair(long a, long b);

    void requireEnabled(long a, long b);

    void checkBlocks(long a, long b);
}
