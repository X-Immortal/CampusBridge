package com.campusbridge.core.chat.service.impl;

import com.campusbridge.core.account.service.AccountReadService;
import com.campusbridge.core.chat.entity.Conversation;
import com.campusbridge.core.chat.mapper.ConversationMapper;
import com.campusbridge.core.chat.mapper.UserBlockMapper;
import com.campusbridge.core.chat.service.ChatAccess;
import com.campusbridge.core.common.BusinessException;
import com.campusbridge.core.common.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatAccessImpl implements ChatAccess {
    private final ConversationMapper conversations;
    private final UserBlockMapper blocks;
    private final AccountReadService accounts;

    @Override
    public Conversation owned(long id, long userId) {
        return requireConversation(conversations.owned(id, userId));
    }

    @Override
    public Conversation lockOwned(long id, long userId) {
        return requireConversation(conversations.ownedForUpdate(id, userId));
    }

    private Conversation requireConversation(Conversation row) {
        if (row == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return row;
    }

    @Override
    public Conversation lockPair(long a, long b) {
        if (a == b) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请选择其他用户");
        }
        requireEnabled(a, b);
        long first = Math.min(a, b);
        long second = Math.max(a, b);
        // 拉黑可以先登记用户对。首次正式创建私聊时才加入会话参与者。
        conversations.ensurePair(first, second);
        return requireConversation(conversations.lockPair(first, second));
    }

    @Override
    public void lockExistingPair(long a, long b) {
        conversations.lockPair(Math.min(a, b), Math.max(a, b));
    }

    @Override
    public void requireEnabled(long a, long b) {
        if (!accounts.enabled(a) || !accounts.enabled(b)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }

    @Override
    public void checkBlocks(long a, long b) {
        if (blocks.existsEitherDirection(a, b)) {
            throw new BusinessException(ErrorCode.CONVERSATION_BLOCKED);
        }
    }
}
