package com.campusbridge.chat.service.impl;

import com.campusbridge.common.store.OrderedUserPair;
import com.campusbridge.account.service.AccountReadService;
import com.campusbridge.chat.entity.Conversation;
import com.campusbridge.chat.mapper.ConversationMapper;
import com.campusbridge.chat.mapper.UserBlockMapper;
import com.campusbridge.chat.service.ChatAccess;
import com.campusbridge.common.error.BusinessException;
import com.campusbridge.common.error.ErrorCode;
import com.github.f4b6a3.uuid.UuidCreator;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ChatAccessImpl implements ChatAccess {
    private final ConversationMapper conversations;
    private final UserBlockMapper blocks;
    private final AccountReadService accounts;

    @Override
    public Conversation owned(UUID id, UUID userId) {
        return requireConversation(conversations.owned(id, userId));
    }

    @Override
    public Conversation lockOwned(UUID id, UUID userId) {
        return requireConversation(conversations.ownedForUpdate(id, userId));
    }

    private Conversation requireConversation(Conversation row) {
        if (row == null) {
            throw new BusinessException(ErrorCode.CONVERSATION_NOT_FOUND);
        }
        return row;
    }

    @Override
    public Conversation lockPair(UUID a, UUID b) {
        if (a.equals(b)) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "请选择其他用户");
        }
        requireEnabled(a, b);
        var pair = new OrderedUserPair(a, b);
        // 拉黑可以先登记用户对。首次正式创建私聊时才加入会话参与者。
        conversations.ensurePair(UuidCreator.getTimeOrderedEpoch(), pair.first(), pair.second());
        return requireConversation(conversations.lockPair(pair.first(), pair.second()));
    }

    @Override
    public void lockExistingPair(UUID a, UUID b) {
        var pair = new OrderedUserPair(a, b);
        conversations.lockPair(pair.first(), pair.second());
    }

    @Override
    public void requireEnabled(UUID a, UUID b) {
        if (!accounts.enabled(a) || !accounts.enabled(b)) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }
    }

    @Override
    public void checkBlocks(UUID a, UUID b) {
        if (blocks.existsEitherDirection(a, b)) {
            throw new BusinessException(ErrorCode.CONVERSATION_BLOCKED);
        }
    }
}
